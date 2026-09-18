package com.tamdao.service.impl;

import com.tamdao.domain.OrderStatus;
import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.modal.Branch;
import com.tamdao.modal.Inventory;
import com.tamdao.modal.Order;
import com.tamdao.modal.OrderItem;
import com.tamdao.modal.Refund;
import com.tamdao.modal.User;
import com.tamdao.payload.dto.RefundDTO;
import com.tamdao.repository.BranchRepository;
import com.tamdao.repository.OrderRepository;
import com.tamdao.repository.RefundRepository;
import com.tamdao.repository.InventoryRepository;
import com.tamdao.service.RefundService;
import com.tamdao.service.UserService;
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

    @Override
    @Transactional
    public Refund createRefund(RefundDTO refundDTO) {
        User currentCashier = userService.getCurrentUser();

        Order order = orderRepository.findById(refundDTO.getOrderId())
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Order not found"));

        if (order.getStatus() == OrderStatus.REFUNDED) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Order has already been refunded");
        }

        if (order.getBranch() == null || currentCashier.getBranch() == null
                || !order.getBranch().getId().equals(currentCashier.getBranch().getId())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "Cashier cannot refund an order from another branch");
        }

        Branch branch = branchRepository.findById(order.getBranch().getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found"));

        if (order.getItems() == null || order.getItems().isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Order has no items to return");
        }

        for (OrderItem orderItem : order.getItems()) {
            Inventory inventory = inventoryRepository.findByBranchIdAndProductId(
                    branch.getId(), orderItem.getProduct().getId());
            if (inventory == null) {
                throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND,
                        "Inventory not found for product: " + orderItem.getProduct().getName());
            }
            inventory.setQuantity(inventory.getQuantity() + orderItem.getQuantity());
            inventoryRepository.save(inventory);
        }

        Refund refund = new Refund();
        refund.setOrder(order);
        refund.setCashier(currentCashier);
        refund.setReason(refundDTO.getReason());
        refund.setAmount(order.getTotalAmount());
        refund.setCreatedAt(LocalDateTime.now());
        refund.setBranch(branch);
        String refundMethod = refundDTO.getRefundMethod();
        if (refundMethod != null && !refundMethod.isBlank()) {
            try {
                refund.setPaymentType(com.tamdao.domain.PaymentType.valueOf(refundMethod.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                throw new BusinessException(ErrorCode.INVALID_REQUEST, "Invalid refund payment method");
            }
        } else {
            refund.setPaymentType(order.getPaymentType());
        }

        Refund savedRefund = refundRepository.save(refund);
        order.setStatus(OrderStatus.REFUNDED);
        orderRepository.save(order);
        return savedRefund;
    }

    @Override
    public List<Refund> getAllRefunds() {
        return refundRepository.findAll();
    }

    @Override
    public List<Refund> getRefundsByCashier(Long cashierId) {
        return refundRepository.findByCashierId(cashierId);
    }

    @Override
    public List<Refund> getRefundsByShiftReport(Long shiftReportId) {
        return refundRepository.findByShiftReportId(shiftReportId);
    }

    @Override
    public List<Refund> getRefundsByCashierAndDateRange(Long cashierId, LocalDateTime from, LocalDateTime to) {
        return refundRepository.findByCashierIdAndCreatedAtBetween(cashierId, from, to);
    }

    @Override
    public List<Refund> getRefundsByBranch(Long branchId) {
        return refundRepository.findByBranchId(branchId);
    }

    @Override
    public Refund getRefundById(Long id) {
        return refundRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Refund not found"));
    }

    @Override
    public void deleteRefund(Long refundId) {
        Refund refund = refundRepository.findById(refundId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Refund not found"));
        User currentUser = userService.getCurrentUser();
        refund.setDeletedBy(currentUser.getId());
        refundRepository.delete(refund);
    }
}
