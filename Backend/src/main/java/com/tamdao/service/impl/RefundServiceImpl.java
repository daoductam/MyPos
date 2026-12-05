package com.tamdao.service.impl;

import com.tamdao.domain.OrderStatus;
import com.tamdao.domain.UserRole;
import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.modal.Branch;
import com.tamdao.modal.Inventory;
import com.tamdao.modal.Order;
import com.tamdao.modal.OrderItem;
import com.tamdao.modal.Refund;
import com.tamdao.modal.ShiftReport;
import com.tamdao.modal.User;
import com.tamdao.payload.dto.RefundDTO;
import com.tamdao.repository.BranchRepository;
import com.tamdao.repository.InventoryRepository;
import com.tamdao.repository.OrderRepository;
import com.tamdao.repository.RefundRepository;
import com.tamdao.repository.UserRepository;
import com.tamdao.repository.ShiftReportRepository;
import com.tamdao.service.RefundService;
import com.tamdao.service.UserService;
import com.tamdao.util.SecurityUtil;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class RefundServiceImpl implements RefundService {

    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final UserService userService;
    private final BranchRepository branchRepository;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;
    private final ShiftReportRepository shiftReportRepository;
    private final SecurityUtil securityUtil;

    @Override
    @Transactional
    public Refund createRefund(RefundDTO refundDTO) {
        if (refundDTO == null || refundDTO.getOrderId() == null
                || refundDTO.getRefundMethod() == null
                || refundDTO.getReason() == null || refundDTO.getReason().isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "Order, refund reason, and refund method are required");
        }

        User currentCashier = userService.getCurrentUser();

        Order order = orderRepository.findById(refundDTO.getOrderId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        Branch branch = currentCashier.getBranch();
        if (branch == null || order.getBranch() == null
                || !branch.getId().equals(order.getBranch().getId())) {
            throw new BusinessException(ErrorCode.SCOPE_VIOLATION,
                    "The order does not belong to the current branch");
        }

        if (order.getStatus() == OrderStatus.REFUNDED) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Order has already been refunded");
        }

        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Order has no items to return");
        }

        List<Long> productIds = order.getItems().stream()
                .map(item -> item.getProduct().getId())
                .distinct()
                .toList();
        var inventories = inventoryRepository
                .findByBranchIdAndProductIdInWithLock(branch.getId(), productIds);
        var inventoryByProduct = inventories.stream()
                .collect(java.util.stream.Collectors.toMap(
                        inventory -> inventory.getProduct().getId(),
                        java.util.function.Function.identity()));
        for (var item : order.getItems()) {
            if (!inventoryByProduct.containsKey(item.getProduct().getId())) {
                throw new BusinessException(ErrorCode.OUT_OF_STOCK,
                        "Product inventory is not assigned to this branch");
            }
        }

        Refund refund = new Refund();
        refund.setOrder(order);
        refund.setCashier(currentCashier);
        refund.setReason(refundDTO.getReason());
        refund.setAmount(order.getTotalAmount());
        refund.setCreatedAt(LocalDateTime.now());
        refund.setBranch(branch);
        refund.setPaymentType(refundDTO.getRefundMethod());

        order.getItems().forEach(item -> {
            var inventory = inventoryByProduct.get(item.getProduct().getId());
            inventory.setQuantity(inventory.getQuantity() + item.getQuantity());
            inventoryRepository.save(inventory);
        });

        Refund savedRefund = refundRepository.save(refund);
        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);
        return savedRefund;
    }

    @Override
    public List<Refund> getAllRefunds() {
        return refundRepository.findAll().stream()
                .filter(refund -> {
                    try {
                        securityUtil.checkBranchAccess(refund.getBranch());
                        return true;
                    } catch (BusinessException ignored) {
                        return false;
                    }
                })
                .toList();
    }

    @Override
    public List<Refund> getRefundsByCashier(Long cashierId) {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "Cashier not found"));
        checkCashierAccess(cashier);
        return refundRepository.findByCashierId(cashierId);
    }

    @Override
    public List<Refund> getRefundsByShiftReport(Long shiftReportId) {
        ShiftReport shiftReport = shiftReportRepository.findById(shiftReportId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Shift report not found"));
        securityUtil.checkBranchAccess(shiftReport.getBranch());
        return refundRepository.findByShiftReportId(shiftReportId);
    }

    @Override
    public List<Refund> getRefundsByCashierAndDateRange(Long cashierId, LocalDateTime from, LocalDateTime to) {
        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND, "Cashier not found"));
        checkCashierAccess(cashier);
        return refundRepository.findByCashierIdAndCreatedAtBetween(cashierId, from, to);
    }

    @Override
    public List<Refund> getRefundsByBranch(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found"));
        securityUtil.checkBranchAccess(branch);
        return refundRepository.findByBranchId(branchId);
    }

    @Override
    public Refund getRefundById(Long id) {
        Refund refund = refundRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Refund not found"));
        securityUtil.checkBranchAccess(refund.getBranch());
        return refund;
    }

    @Override
    public void deleteRefund(Long refundId) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Refund not found"));
        securityUtil.checkBranchAccess(refund.getBranch());
        User currentUser = userService.getCurrentUser();
        refund.setDeletedBy(currentUser.getId());
        refundRepository.delete(refund);
    }

    private void checkCashierAccess(User cashier) {
        User currentUser = userService.getCurrentUser();
        if (currentUser.getRole() == UserRole.ROLE_BRANCH_CASHIER
                && !currentUser.getId().equals(cashier.getId())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED,
                    "Cashiers can only access their own refunds");
        }
        securityUtil.checkBranchAccess(cashier.getBranch());
    }
}
