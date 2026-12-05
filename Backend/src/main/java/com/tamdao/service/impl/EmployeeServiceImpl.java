package com.tamdao.service.impl;

import com.tamdao.domain.UserRole;
import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.mapper.UserMapper;
import com.tamdao.modal.Branch;
import com.tamdao.modal.Store;
import com.tamdao.modal.User;
import com.tamdao.payload.dto.UserDTO;
import com.tamdao.repository.BranchRepository;
import com.tamdao.repository.StoreRepository;
import com.tamdao.repository.UserRepository;
import com.tamdao.service.EmployeeService;
import com.tamdao.util.SecurityUtil;
import com.tamdao.authorization.ScopeType;
import com.tamdao.repository.authorization.AuthorizationAssignmentRepository;
import com.tamdao.service.AuthorizationService;
import com.tamdao.service.AuthService;
import com.tamdao.service.AuthorizationMutationService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private final UserRepository userRepository;
    private final StoreRepository storeRepository;
    private final BranchRepository branchRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.tamdao.service.UserService userService;
    private final SecurityUtil securityUtil;
    private final AuthorizationMutationService authorizationMutationService;
    private final AuthorizationAssignmentRepository authorizationAssignmentRepository;
    private final AuthorizationService authorizationService;
    private final AuthService authService;

    @Override
    @Transactional
    public UserDTO createStoreEmployee(UserDTO dto, Long storeId) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Store not found with ID: " + storeId));
        securityUtil.checkAuthority(store);

        Branch branch = null;

        if (dto.getRole() == UserRole.ROLE_BRANCH_MANAGER || dto.getRole() == UserRole.ROLE_CASHIER
                || dto.getRole() == UserRole.ROLE_BRANCH_CASHIER || dto.getRole() == UserRole.ROLE_BRANCH_ADMIN) {
            if (dto.getBranchId() == null) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "Branch ID is required for Branch roles.");
            }

            branch = branchRepository.findById(dto.getBranchId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found with ID: " + dto.getBranchId()));
            if (branch.getStore() == null || !store.getId().equals(branch.getStore().getId())) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "Branch does not belong to the selected store");
            }
        }

        User employee = UserMapper.toEntity(dto);
        employee.setStore(store);
        employee.setBranch(branch);
        employee.setPassword(passwordEncoder.encode(employee.getPassword()));

        User isExist = userRepository.findByEmail(dto.getEmail());
        if (isExist != null && !Boolean.TRUE.equals(isExist.getDeleted())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "An employee with this email already exists");
        }

        User savedEmployee = userRepository.save(employee);

        if (dto.getRole() == UserRole.ROLE_BRANCH_MANAGER && branch != null) {
            branch.setManager(savedEmployee);
            branchRepository.save(branch);
        }

        authorizationMutationService.replaceAssignments(
                savedEmployee,
                canonicalRole(dto.getRole()),
                branch == null ? ScopeType.STORE : ScopeType.BRANCH,
                store.getId(),
                branch == null ? null : branch.getId(),
                "EMPLOYEE_CREATED");

        return UserMapper.toDTO(savedEmployee);
    }

    @Override
    public User createBranchEmployee(User employee, Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found with ID: " + branchId));
        securityUtil.checkBranchAccess(branch);

        User currentUser = userService.getCurrentUser();
        UserRole requestedRole = employee.getRole();
        if (requestedRole != UserRole.ROLE_CASHIER
                && requestedRole != UserRole.ROLE_BRANCH_CASHIER
                && requestedRole != UserRole.ROLE_BRANCH_MANAGER
                && requestedRole != UserRole.ROLE_BRANCH_ADMIN) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "Invalid role for branch employee. Must be ROLE_BRANCH_MANAGER or ROLE_CASHIER");
        }
        if (currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER
                && requestedRole != UserRole.ROLE_BRANCH_CASHIER
                && requestedRole != UserRole.ROLE_CASHIER) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED,
                    "Branch managers can only create cashiers");
        }

        employee.setPassword(passwordEncoder.encode(employee.getPassword()));
        employee.setBranch(branch);
        employee.setStore(branch.getStore());

        User isExist = userRepository.findByEmail(employee.getEmail());
        if (isExist != null && !Boolean.TRUE.equals(isExist.getDeleted())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "An employee with this email already exists");
        }

        User savedEmployee = userRepository.save(employee);
        authorizationMutationService.replaceAssignments(
                savedEmployee,
                canonicalRole(savedEmployee.getRole()),
                ScopeType.BRANCH,
                branch.getStore().getId(),
                branch.getId(),
                "EMPLOYEE_CREATED");
        return savedEmployee;
    }

    @Override
    public User updateEmployee(Long employeeId, User employeeDetails) {
        User existingEmployee = findEmployeeById(employeeId);
        User currentUser = userService.getCurrentUser();

        checkEmployeeScope(existingEmployee);

        UserRole requestedRole = employeeDetails.getRole() != null
                ? employeeDetails.getRole() : existingEmployee.getRole();
        if (requestedRole != UserRole.ROLE_BRANCH_CASHIER
                && requestedRole != UserRole.ROLE_BRANCH_MANAGER
                && requestedRole != UserRole.ROLE_BRANCH_ADMIN
                && requestedRole != UserRole.ROLE_STORE_MANAGER
                && requestedRole != UserRole.ROLE_STORE_ADMIN) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Invalid employee role");
        }
        if (currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER
                && requestedRole != UserRole.ROLE_BRANCH_CASHIER) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED,
                    "Branch managers can only manage cashiers");
        }
        if ((currentUser.getRole() == UserRole.ROLE_BRANCH_ADMIN
                || currentUser.getRole() == UserRole.ROLE_BRANCH_MANAGER)
                && (requestedRole == UserRole.ROLE_STORE_ADMIN
                || requestedRole == UserRole.ROLE_STORE_MANAGER)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED,
                    "Branch staff cannot promote an employee to a store role");
        }

        if (employeeDetails.getFullName() != null) {
            existingEmployee.setFullName(employeeDetails.getFullName());
        }
        if (employeeDetails.getEmail() != null) {
            existingEmployee.setEmail(employeeDetails.getEmail());
        }
        if (employeeDetails.getPhone() != null) {
            existingEmployee.setPhone(employeeDetails.getPhone());
        }
        if (employeeDetails.getRole() != null) {
            existingEmployee.setRole(employeeDetails.getRole());
        }

        // Update branch if role is branch role and branch is specified
        if (employeeDetails.getBranch() != null && employeeDetails.getBranch().getId() != null) {
            Branch branch = branchRepository.findById(employeeDetails.getBranch().getId())
                    .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found with ID: " + employeeDetails.getBranch().getId()));
            securityUtil.checkBranchAccess(branch);
            existingEmployee.setBranch(branch);
            existingEmployee.setStore(branch.getStore());
        } else if (existingEmployee.getRole() == UserRole.ROLE_STORE_ADMIN || existingEmployee.getRole() == UserRole.ROLE_STORE_MANAGER) {
            existingEmployee.setBranch(null);
        }

        User updatedEmployee = userRepository.save(existingEmployee);
        if (updatedEmployee.getStore() != null) {
            authorizationMutationService.replaceAssignments(
                    updatedEmployee,
                    canonicalRole(updatedEmployee.getRole()),
                    updatedEmployee.getBranch() == null ? ScopeType.STORE : ScopeType.BRANCH,
                    updatedEmployee.getStore().getId(),
                    updatedEmployee.getBranch() == null ? null : updatedEmployee.getBranch().getId(),
                    "EMPLOYEE_UPDATED");
        }
        return updatedEmployee;
    }

    @Override
    @Transactional
    public User setAccessEnabled(Long employeeId, boolean enabled) {
        User employee = findEmployeeById(employeeId);
        boolean current = employee.getAccessEnabled() == null || employee.getAccessEnabled();
        if (current == enabled) {
            return employee;
        }

        employee.setAccessEnabled(enabled);
        User updatedEmployee = userRepository.save(employee);
        authorizationAssignmentRepository.incrementAuthorizationVersion(employeeId);
        authorizationService.invalidate(employeeId);
        return updatedEmployee;
    }

    @Override
    public void requestPasswordReset(Long employeeId) {
        User employee = findEmployeeById(employeeId);
        authService.createPasswordResetToken(employee.getEmail());
    }

    @Override
    public void deleteEmployee(Long employeeId) {
        User employee = findEmployeeById(employeeId);
        checkEmployeeScope(employee);
        User currentUser = userService.getCurrentUser();
        if (employee.getId().equals(currentUser.getId())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "You cannot delete your own account");
        }
        employee.setDeletedBy(currentUser.getId());
        authorizationMutationService.revokeAssignments(employee, "EMPLOYEE_DELETED");
        userRepository.delete(employee);
    }

    @Override
    public User findEmployeeById(Long employeeId) {
        Optional<User> opt = userRepository.findById(employeeId);
        if (opt.isPresent()) {
            return opt.get();
        }
        throw new BusinessException(ErrorCode.USER_NOT_FOUND, "Employee not found with ID: " + employeeId);
    }

    @Override
    public List<User> findStoreEmployees(Long storeId, UserRole role) {
        Store store = storeRepository.findById(storeId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Store not found with ID: " + storeId));
        User currentUser = userService.getCurrentUser();
        List<User> allEmployees = userRepository.findByStoreId(storeId);
        return allEmployees.stream()
                .filter(u -> !Boolean.TRUE.equals(u.getDeleted()))
                .filter(u -> u.getRole() != UserRole.ROLE_ADMIN)
                .filter(u -> u.getRole() != UserRole.ROLE_STORE_ADMIN)
                .filter(u -> !u.getId().equals(currentUser.getId()))
                .collect(Collectors.toList());
    }

    @Override
    public List<User> findBranchEmployees(Long branchId, UserRole role) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found with ID: " + branchId));
        securityUtil.checkBranchAccess(branch);
        return userRepository.findByBranchId(branch.getId()).stream()
                .filter(user -> !Boolean.TRUE.equals(user.getDeleted()))
                .filter(user -> role == null || canonicalRole(user.getRole()).equals(canonicalRole(role)))
                .collect(Collectors.toList());
    }

    @Override
    public List<UserDTO> getDeletedEmployees(Long storeId) {
        return userRepository.findDeletedByStoreId(storeId).stream()
                .map(UserMapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @org.springframework.transaction.annotation.Transactional
    public void restoreEmployee(Long id) {
        int updated = userRepository.restoreById(id);
        if (updated == 0) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Employee not found in trash");
        }
    }

    private void checkEmployeeScope(User employee) {
        if (employee.getBranch() != null) {
            securityUtil.checkBranchAccess(employee.getBranch());
            return;
        }
        if (employee.getStore() != null) {
            securityUtil.checkAuthority(employee.getStore());
            return;
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED, "Employee is not assigned to an accessible store or branch");
    }

    private String canonicalRole(UserRole role) {
        if (role == null) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Employee role is required");
        }
        return switch (role) {
            case ROLE_BRANCH_ADMIN, ROLE_BRANCH_MANAGER -> "ROLE_BRANCH_MANAGER";
            case ROLE_BRANCH_CASHIER, ROLE_CASHIER -> "ROLE_CASHIER";
            case ROLE_STORE_ADMIN -> "ROLE_STORE_ADMIN";
            case ROLE_STORE_MANAGER -> "ROLE_STORE_MANAGER";
            case ROLE_CUSTOMER -> "ROLE_CUSTOMER";
            case ROLE_ADMIN -> throw new BusinessException(ErrorCode.INVALID_REQUEST, "Platform admin cannot be created as an employee");
        };
    }
}
