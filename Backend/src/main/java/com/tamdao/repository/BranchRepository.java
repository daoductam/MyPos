package com.tamdao.repository;

import com.tamdao.modal.Branch;
import com.tamdao.payload.dto.BranchDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BranchRepository extends JpaRepository<Branch, Long> {

    List<Branch> findByStoreId(Long storeId);





    @Query("SELECT COUNT(b) FROM Branch b WHERE b.store.id = :storeAdminId")
    int countByStoreAdminId(@Param("storeAdminId") Long storeAdminId);

    @Query("""
        SELECT COUNT(b)
        FROM Branch b
        WHERE b.store.id = :storeAdminId
        AND MONTH(b.createdAt) = MONTH(CURRENT_DATE)
    """)
    int countNewBranchesThisMonth(@Param("storeAdminId") Long storeAdminId);

    @Query("""
        SELECT b.name
        FROM Branch b
        JOIN Order o ON o.branch.id = b.id
        WHERE b.store.id = :storeAdminId
        AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
        AND EXISTS (
            SELECT 1 FROM Order completedOrder
            WHERE completedOrder.branch.id = b.id
            AND (completedOrder.status IS NULL OR completedOrder.status = com.tamdao.domain.OrderStatus.COMPLETED)
        )
        GROUP BY b.id
        ORDER BY SUM(o.totalAmount) DESC
    """)
    List<String> findTopBranchBySales(@Param("storeAdminId") Long storeAdminId);

    @Query("""
        SELECT new com.tamdao.payload.dto.BranchDTO(
        b.id, b.name, b.address
        )
        FROM Branch b
        WHERE b.store.id = :storeAdminId
        AND b.id NOT IN (
            SELECT DISTINCT o.branch.id
            FROM Order o
            WHERE DATE(o.createdAt) = CURRENT_DATE
            AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
        )
    """)
    List<BranchDTO> findBranchesWithNoSalesToday(@Param("storeAdminId") Long storeAdminId);

    // Soft delete: trash & restore (native queries bypass @SQLRestriction)
    @Query(value = "SELECT * FROM branches WHERE deleted = true AND store_id = :storeId", nativeQuery = true)
    List<Branch> findDeletedByStoreId(@Param("storeId") Long storeId);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "UPDATE branches SET deleted = false, deleted_at = NULL, deleted_by = NULL WHERE id = :id AND deleted = true", nativeQuery = true)
    int restoreById(@Param("id") Long id);

}
