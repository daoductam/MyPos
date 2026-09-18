package com.tamdao.service.impl;

import com.tamdao.domain.UserRole;
import com.tamdao.modal.Order;
import com.tamdao.payload.StoreAnalysis.*;
import com.tamdao.repository.*;
import com.tamdao.service.StoreAnalyticsService;
import com.tamdao.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StoreAnalyticsServiceImpl implements StoreAnalyticsService {

    private final BranchRepository branchRepository;
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final RefundRepository refundRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final StoreRepository storeRepository;
    private final SecurityUtil securityUtil;

    @Override
    public StoreOverviewDTO getStoreOverview(Long storeId) {
        requireStoreAccess(storeId);
        List<UserRole> roles = new ArrayList<>();
        roles.add(UserRole.ROLE_STORE_MANAGER);
        roles.add(UserRole.ROLE_BRANCH_ADMIN);
        roles.add(UserRole.ROLE_BRANCH_CASHIER);
        roles.add(UserRole.ROLE_BRANCH_MANAGER);

        return StoreOverviewDTO.builder()
                .totalBranches(branchRepository.countByStoreAdminId(storeId))
                .totalSales(orderRepository.sumTotalSalesByStoreAdmin(storeId).orElse(Double.valueOf(0)))
                .totalOrders(orderRepository.countByStoreAdminId(storeId))
                .totalEmployees(userRepository.countByStoreAdminIdAndRoles(storeId,roles))
                .totalCustomers(customerRepository.countByStoreAdminId(storeId))
                .totalRefunds(refundRepository.countByStoreAdminId(storeId))
                .totalProducts(productRepository.countByStoreAdminId(storeId))
//                .topBranchName(branchRepository.findTopBranchBySales(storeAdminId))
                .build();
    }

    @Override
    public TimeSeriesDataDTO getSalesTrends(Long storeId, String period) {
        requireStoreAccess(storeId);
        String normalizedPeriod = period == null ? "DAILY" : period.trim().toUpperCase();
        List<TimeSeriesPointDTO> points;
        switch (normalizedPeriod) {
            case "MONTHLY" -> points = getMonthlySalesGraph(storeId);
            case "DAILY" -> points = getDailySalesGraph(storeId);
            case "WEEKLY" -> points = getDailySalesGraph(storeId);
            default -> throw new IllegalArgumentException("period must be DAILY, WEEKLY or MONTHLY");
        }
        return TimeSeriesDataDTO.builder().period(normalizedPeriod).points(points).build();
    }

    @Override
    public List<TimeSeriesPointDTO> getMonthlySalesGraph(Long storeId) {
        requireStoreAccess(storeId);
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(365);

        List<Order> orders = orderRepository.findAllByStoreAdminAndCreatedAtBetween(storeId, start, end);

        Map<YearMonth, Double> grouped = orders.stream()
                .collect(Collectors.groupingBy(
                        order -> YearMonth.from(order.getCreatedAt()),  // Group by Year-Month
                        Collectors.summingDouble(order ->
                                order.getTotalAmount() != null ? order.getTotalAmount().doubleValue() : 0.0
                        )
                ));

        return grouped.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new TimeSeriesPointDTO(
                        entry.getKey().atDay(1).atStartOfDay(), // Convert YearMonth to LocalDateTime
                        entry.getValue()
                ))
                .collect(Collectors.toList());
    }

    @Override
    public List<TimeSeriesPointDTO> getDailySalesGraph(Long storeId) {
        requireStoreAccess(storeId);
//        return null;
        LocalDateTime end = LocalDateTime.now();
        LocalDateTime start = end.minusDays(6);
        return orderRepository.getDailySales(storeId, start, end);
    }

    @Override
    public List<CategorySalesDTO> getSalesByCategory(Long storeId) {
        requireStoreAccess(storeId);
        return productRepository.getSalesGroupedByCategory(storeId);
    }

    @Override
    public List<PaymentInsightDTO> getSalesByPaymentMethod(Long storeId) {
        requireStoreAccess(storeId);
        return orderRepository.getSalesByPaymentMethod(storeId);
    }

    @Override
    public List<BranchSalesDTO> getSalesByBranch(Long storeId) {
        requireStoreAccess(storeId);
        return orderRepository.getSalesByBranch(storeId);
    }

    @Override
    public List<PaymentInsightDTO> getPaymentBreakdown(Long storeId) {
        requireStoreAccess(storeId);
        return orderRepository.getSalesByPaymentMethod(storeId);
    }

    @Override
    public BranchPerformanceDTO getBranchPerformance(Long storeId) {
        requireStoreAccess(storeId);
        return BranchPerformanceDTO.builder()
                .branchSales(orderRepository.getSalesByBranch(storeId))
                .newBranchesThisMonth(branchRepository.countNewBranchesThisMonth(storeId))
//                .topBranch(branchRepository.findTopBranchBySales(storeAdminId))
                .build();
    }

    @Override
    public StoreAlertDTO getStoreAlerts(Long storeId) {
        requireStoreAccess(storeId);
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        userRepository.findInactiveCashiers(storeId, sevenDaysAgo);

        return StoreAlertDTO.builder()
                .lowStockAlerts(productRepository.findLowStockProducts(storeId))
                .noSalesToday(branchRepository.findBranchesWithNoSalesToday(storeId))
                .refundSpikeAlerts(refundRepository.findRefundSpikes(storeId))
                .inactiveCashiers(userRepository.findInactiveCashiers(storeId, sevenDaysAgo))
                .build();
    }

    private void requireStoreAccess(Long storeId) {
        var store = storeRepository.findById(storeId)
                .orElseThrow(() -> new IllegalArgumentException("Store not found"));
        securityUtil.checkAuthority(store);
    }
}
