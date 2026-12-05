package com.tamdao.repository;

import com.tamdao.modal.Order;
import com.tamdao.modal.User;
import com.tamdao.domain.OrderStatus;
import com.tamdao.payload.StoreAnalysis.BranchSalesDTO;
import com.tamdao.payload.StoreAnalysis.PaymentInsightDTO;
import com.tamdao.payload.StoreAnalysis.TimeSeriesPointDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByCustomerId(Long customerId);
    List<Order> findByBranchId(Long branchId);
    List<Order> findByCashierId(Long cashierId);

    @Query("SELECT o FROM Order o WHERE o.branch.id = :branchId " +
           "AND (:customerId IS NULL OR o.customer.id = :customerId) " +
           "AND (:cashierId IS NULL OR o.cashier.id = :cashierId) " +
           "AND (:paymentType IS NULL OR o.paymentType = :paymentType) " +
           "AND (:status IS NULL OR o.status = :status) " +
           "ORDER BY o.createdAt DESC")
    List<Order> findOrdersFiltered(@Param("branchId") Long branchId,
                                   @Param("customerId") Long customerId,
                                   @Param("cashierId") Long cashierId,
                                   @Param("paymentType") com.tamdao.domain.PaymentType paymentType,
                                   @Param("status") OrderStatus status);

    List<Order> findByBranchIdAndCreatedAtBetween(Long branchId,
                                                  LocalDateTime start,
                                                  LocalDateTime end);
    List<Order> findByCashierAndCreatedAtBetween(User cashier,
                                                 LocalDateTime start,
                                                 LocalDateTime end);
    @Query("""
        SELECT o
        FROM Order o
        WHERE o.branch.id = :branchId
        AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
        ORDER BY o.createdAt DESC
    """)
    List<Order> findTop5ByBranchIdOrderByCreatedAtDesc(@Param("branchId") Long branchId);

    @Query(""" 
            SELECT SUM(o.totalAmount) 
            FROM Order o 
            WHERE o.branch.id = :branchId  
            AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
            AND o.createdAt BETWEEN :start AND :end
            AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
           """)
    Optional<BigDecimal> getTotalSalesBetween(@Param("branchId") Long branchId,
                                              @Param("start") LocalDateTime start,
                                              @Param("end") LocalDateTime end);

    @Query("""
        SELECT u.id, u.fullName, COUNT(o) AS totalOrders, SUM(o.totalAmount) AS totalRevenue
        FROM Order o
        JOIN o.cashier u
        WHERE o.branch.id = :branchId
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
        GROUP BY u.id, u.fullName
        ORDER BY totalRevenue DESC
    """)
    List<Object[]> getTopCashiersByRevenue(@Param("branchId") Long branchId);

    @Query("""
        SELECT COUNT(o)
        FROM Order o
        WHERE o.branch.id = :branchId
        AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
        AND DATE(o.createdAt) = :date
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
    """)
    int countOrdersByBranchAndDate(@Param("branchId") Long branchId,
                                   @Param("date") LocalDate date);

    @Query("""
        SELECT COUNT(DISTINCT o.cashier.id)
        FROM Order o
        WHERE o.branch.id = :branchId
        AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
        AND DATE(o.createdAt) = :date
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
    """)
    int countDistinctCashiersByBranchAndDate(@Param("branchId") Long branchId,
                                             @Param("date") LocalDate date);

    @Query("""
        SELECT COALESCE(SUM(o.totalAmount), 0)
        FROM Order o
        WHERE o.branch.store.id = :storeId
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
    """)
    Optional<Double> sumCompletedSalesByStoreId(@Param("storeId") Long storeId);

    @Query("""
        SELECT COUNT(o)
        FROM Order o
        WHERE o.branch.store.id = :storeId
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
    """)
    long countCompletedOrdersByStoreId(@Param("storeId") Long storeId);

    @Query("""
    SELECT o.paymentType, SUM(o.totalAmount), COUNT(o)
    FROM Order o
    WHERE o.branch.id = :branchId
    AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
    AND DATE(o.createdAt) = :date
    AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
    GROUP BY o.paymentType
""")
    List<Object[]> getPaymentBreakdownByMethod(
            @Param("branchId") Long branchId,
            @Param("date") LocalDate date
    );

    ////////////////////


        @Query("SELECT SUM(o.totalAmount) FROM Order o WHERE o.branch.store.id = :storeAdminId AND o.status = com.tamdao.domain.OrderStatus.COMPLETED")
        Optional<Double> sumTotalSalesByStoreAdmin(@Param("storeAdminId") Long storeAdminId);

        @Query("SELECT COUNT(o) FROM Order o WHERE o.branch.store.id = :storeAdminId AND o.status = com.tamdao.domain.OrderStatus.COMPLETED")
        int countByStoreAdminId(@Param("storeAdminId") Long storeAdminId);
//

    @Query("""
    SELECT o FROM Order o 
    WHERE o.branch.store.id = :storeAdminId
    AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
    AND o.createdAt BETWEEN :start AND :end
    AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
""")
    List<Order> findAllByStoreAdminAndCreatedAtBetween(@Param("storeAdminId") Long storeAdminId,
                                                       @Param("start") LocalDateTime start,
                                                       @Param("end") LocalDateTime end);



    @Query("""
    SELECT new com.tamdao.payload.StoreAnalysis.TimeSeriesPointDTO(
        o.createdAt,
        SUM(o.totalAmount)
    )
    FROM Order o
     WHERE o.branch.store.id = :storeAdminId
     AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
     AND o.createdAt BETWEEN :start AND :end
     AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
    GROUP BY o.createdAt
    ORDER BY o.createdAt
""")
    List<TimeSeriesPointDTO> getDailySales(@Param("storeAdminId") Long storeAdminId,
                                           @Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end);


    @Query("""
        SELECT new com.tamdao.payload.StoreAnalysis.PaymentInsightDTO(
            o.paymentType,
            SUM(o.totalAmount)
        )
        FROM Order o
        WHERE o.branch.store.id = :storeAdminId
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
        GROUP BY o.paymentType
    """)
        List<PaymentInsightDTO> getSalesByPaymentMethod(@Param("storeAdminId") Long storeAdminId);

        @Query("""
        SELECT new com.tamdao.payload.StoreAnalysis.BranchSalesDTO(
            o.branch.name,
            SUM(o.totalAmount)
        )
        FROM Order o
        WHERE o.branch.store.id = :storeAdminId
        AND o.status = com.tamdao.domain.OrderStatus.COMPLETED
        GROUP BY o.branch.id
    """)
        List<BranchSalesDTO> getSalesByBranch(@Param("storeAdminId") Long storeAdminId);





//    List<Order> findByCustomerId(Long customerId);
}
