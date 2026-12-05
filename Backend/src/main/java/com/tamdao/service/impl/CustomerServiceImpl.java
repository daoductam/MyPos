package com.tamdao.service.impl;

import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.modal.Customer;
import com.tamdao.modal.User;
import com.tamdao.repository.CustomerRepository;
import com.tamdao.repository.BranchRepository;
import com.tamdao.repository.StoreRepository;
import com.tamdao.util.SecurityUtil;
import com.tamdao.service.CustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CustomerServiceImpl implements CustomerService {

    private final CustomerRepository customerRepository;
    private final com.tamdao.service.UserService userService;
    private final BranchRepository branchRepository;
    private final StoreRepository storeRepository;
    private final SecurityUtil securityUtil;

    @Override
    public Customer createCustomer(Customer customer) {
        User currentUser = userService.getCurrentUser();
        Long currentUserId = currentUser.getId();
        customer.setCreatedBy(currentUserId);
        customer.setUpdatedBy(currentUserId);
        customer.setStore(currentUser.getStore());
        customer.setBranch(currentUser.getBranch());
        return customerRepository.save(customer);
    }

    @Override
    public Customer updateCustomer(Long id, Customer customerData) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found with id " + id));
        ensureActive(customer);
        checkCustomerAccess(customer);

        customer.setFullName(customerData.getFullName());
        customer.setEmail(customerData.getEmail());
        customer.setPhone(customerData.getPhone());
        if (customerData.getLoyaltyPoints() != null) {
            customer.setLoyaltyPoints(customerData.getLoyaltyPoints());
        }
        customer.setUpdatedBy(userService.getCurrentUser().getId());

        return customerRepository.save(customer);
    }

    @Override
    public void deleteCustomer(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found with id " + id));
        ensureActive(customer);
        checkCustomerAccess(customer);
        customer.setDeletedBy(userService.getCurrentUser().getId());
        customerRepository.delete(customer);
    }

    @Override
    public Customer getCustomerById(Long id) {
        Customer customer = customerRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found with id " + id));
        ensureActive(customer);
        checkCustomerAccess(customer);
        return customer;
    }

    @Override
    public List<Customer> getAllCustomers() {
        User currentUser = userService.getCurrentUser();
        if (currentUser.getBranch() != null) {
            return customerRepository.findByBranchId(currentUser.getBranch().getId());
        }
        Long storeId = currentUser.getStore() != null
                ? currentUser.getStore().getId()
                : storeRepository.findByStoreAdminId(currentUser.getId()) != null
                    ? storeRepository.findByStoreAdminId(currentUser.getId()).getId()
                    : null;
        return storeId == null ? List.of() : customerRepository.findByStoreId(storeId);
    }

    @Override
    public List<Customer> getCustomersByBranch(Long branchId) {
        var branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found"));
        securityUtil.checkBranchAccess(branch);
        return customerRepository.findByBranchId(branchId);
    }

    @Override
    public List<Customer> searchCustomer(String keyword) {
        String normalized = keyword == null ? "" : keyword.toLowerCase(Locale.ROOT);
        return getAllCustomers().stream()
                .filter(customer -> (customer.getFullName() != null && customer.getFullName().toLowerCase(Locale.ROOT).contains(normalized))
                        || (customer.getEmail() != null && customer.getEmail().toLowerCase(Locale.ROOT).contains(normalized)))
                .toList();
    }

    @Override
    public List<Customer> getDeletedCustomers() {
        User currentUser = userService.getCurrentUser();
        if (currentUser.getBranch() != null) {
            return customerRepository.findDeletedByBranchId(currentUser.getBranch().getId());
        }
        return currentUser.getStore() == null ? List.of()
                : customerRepository.findDeletedByStoreId(currentUser.getStore().getId());
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void restoreCustomer(Long id) {
        int updated = customerRepository.restoreById(id);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found in trash");
        }
    }

    private void checkCustomerAccess(Customer customer) {
        User currentUser = userService.getCurrentUser();
        if (currentUser.getRole() == com.tamdao.domain.UserRole.ROLE_ADMIN) {
            return;
        }
        if (currentUser.getBranch() != null) {
            boolean accessible = customerRepository.findByBranchId(currentUser.getBranch().getId()).stream()
                    .anyMatch(candidate -> candidate.getId().equals(customer.getId()));
            if (!accessible) {
                throw new BusinessException(ErrorCode.UNAUTHORIZED, "You are not authorized to access this customer.");
            }
            return;
        }
        Long storeId = currentUser.getStore() != null
                ? currentUser.getStore().getId()
                : storeRepository.findByStoreAdminId(currentUser.getId()) != null
                    ? storeRepository.findByStoreAdminId(currentUser.getId()).getId()
                    : null;
        boolean accessible = storeId != null && customerRepository.findByStoreId(storeId).stream()
                .anyMatch(candidate -> candidate.getId().equals(customer.getId()));
        if (!accessible) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "You are not authorized to access this customer.");
        }
    }

    private void ensureActive(Customer customer) {
        if (Boolean.TRUE.equals(customer.getDeleted())) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Customer not found with id " + customer.getId());
        }
    }
}
