package com.tamdao.repository;


import com.tamdao.modal.Product;
import com.tamdao.payload.StoreAnalysis.CategorySalesDTO;
import com.tamdao.payload.dto.ProductDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByStoreId(Long storeId);

    @Query("SELECT p FROM Product p " +
            "WHERE p.store.id = :storeId AND (" +
            "LOWER(p.name) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(p.category.name) LIKE LOWER(CONCAT('%', :query, '%')) " +
            "OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :query, '%'))" +
            ")"
    )
    List<Product> searchByKeyword(@Param("storeId") Long storeId,
                                  @Param("query") String query);


// store analysis

    @Query("SELECT COUNT(p) FROM Product p WHERE p.store.id = :storeAdminId")
    int countByStoreAdminId(@Param("storeAdminId") Long storeAdminId);

    @Query("""
        SELECT new com.tamdao.payload.StoreAnalysis.CategorySalesDTO(
            p.category.name,
            SUM(oi.quantity * p.sellingPrice)
        )
        FROM OrderItem oi
        JOIN oi.product p
        JOIN oi.order o
        WHERE p.store.id = :storeAdminId
        AND (o.status IS NULL OR o.status = com.tamdao.domain.OrderStatus.COMPLETED)
        GROUP BY p.category.name
    """)
    List<CategorySalesDTO> getSalesGroupedByCategory(@Param("storeAdminId") Long storeAdminId);

    @Query("""
        SELECT new com.tamdao.payload.dto.ProductDTO(
                p.id,
                p.name,
                p.sku,
                p.description,
                p.mrp,
                p.sellingPrice,
                p.brand,
                p.category.id,
                p.category.name,
                p.store.id,
                p.image,
                p.createdAt,
                p.updatedAt
            )
        FROM Product p 
        WHERE p.store.id = :storeAdminId
        AND p.id NOT IN (
            SELECT i.product.id 
            FROM Inventory i 
            WHERE i.quantity > 0
        )
    """)
    List<ProductDTO> findLowStockProducts(@Param("storeAdminId") Long storeAdminId);

    // Soft delete: trash & restore (native queries bypass @SQLRestriction)
    @Query(value = "SELECT * FROM products WHERE deleted = true AND store_id = :storeId", nativeQuery = true)
    List<Product> findDeletedByStoreId(@Param("storeId") Long storeId);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "UPDATE products SET deleted = false, deleted_at = NULL, deleted_by = NULL WHERE id = :id AND deleted = true", nativeQuery = true)
    int restoreById(@Param("id") Long id);
}
