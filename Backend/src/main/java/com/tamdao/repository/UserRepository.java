package com.tamdao.repository;

import com.tamdao.domain.UserRole;
import com.tamdao.modal.User;

import com.tamdao.payload.dto.UserDTO;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;


public interface UserRepository extends JpaRepository<User, Long> {
	
	User findByEmail(String email);
	Optional<User> findByGoogleSubject(String googleSubject);
	Set<User> findByRole(UserRole role);
	List<User> findByBranchId(Long branchId);
	List<User>findByStoreId(Long storeId);
	List<User> findByStoreAndRoleIn(com.tamdao.modal.Store store, List<UserRole> roles);
	List<User> findByBranchAndRoleIn(com.tamdao.modal.Branch branch, List<UserRole> roles);

//	analysis
@Query("""
        SELECT COUNT(u)
        FROM User u
        WHERE (u.store.id = :storeAdminId OR u.branch.store.id = :storeAdminId)
        AND u.role IN (:roles)
    """)
int countByStoreAdminIdAndRoles(@Param("storeAdminId") Long storeAdminId,
								@Param("roles") List<UserRole> roles);

	@Query("""
    SELECT new com.tamdao.payload.dto.UserDTO(
		u.id,
		u.email,
		u.fullName, u.role, u.branch.name, u.lastLogin
    )
    FROM User u
    WHERE u.lastLogin < :cutoffDate
    AND u.branch.store.id = :storeAdminId
    AND u.role = com.tamdao.domain.UserRole.ROLE_BRANCH_CASHIER
""")
	List<UserDTO> findInactiveCashiers(@Param("storeAdminId") Long storeAdminId,
									   @Param("cutoffDate") LocalDateTime cutoffDate);



// WHERE u.lastLogin < :cutoffDate
//	@Query("""
//        SELECT u.fullName
//        FROM User u
//        Where u.branch.store.storeAdmin.id=:storeAdminId
//        AND u.role = com.tamdaoao.domain.UserRole.ROLE_BRANCH_CASHIER
//    """)
//	List<String> findInactiveCashiers(@Param("storeAdminId") Long storeAdminId,
//									  @Param("cutoffDate") LocalDateTime cutoffDate
//									  );


//	@Query("""
//    SELECT u FROM User u
//    WHERE u.store.id = :storeAdminId
//    AND u.role = 'ROLE_BRANCH_CASHIER'
//    AND (u.updatedAt IS NULL OR u.updatedAt < :cutoffDate)
//    """)
//	List<User> findInactiveCashiers(@Param("storeAdminId") Long storeAdminId,
//									@Param("cutoffDate") LocalDateTime cutoffDate);

    // Soft delete: trash & restore (native queries bypass @SQLRestriction)
    @Query(value = "SELECT * FROM users WHERE deleted = true AND store_id = :storeId", nativeQuery = true)
    List<User> findDeletedByStoreId(@Param("storeId") Long storeId);

    @org.springframework.data.jpa.repository.Modifying
    @Query(value = "UPDATE users SET deleted = false, deleted_at = NULL, deleted_by = NULL WHERE id = :id AND deleted = true", nativeQuery = true)
    int restoreById(@Param("id") Long id);

}
