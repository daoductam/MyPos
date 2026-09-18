package com.tamdao.service.impl;

import com.tamdao.exception.BusinessException;
import com.tamdao.exception.ErrorCode;
import com.tamdao.mapper.InventoryMapper;
import com.tamdao.modal.Branch;
import com.tamdao.modal.Inventory;
import com.tamdao.modal.Product;
import com.tamdao.payload.dto.InventoryDTO;
import com.tamdao.repository.BranchRepository;
import com.tamdao.repository.InventoryRepository;
import com.tamdao.repository.ProductRepository;
import com.tamdao.service.InventoryService;
import com.tamdao.util.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Service
public class InventoryServiceImpl implements InventoryService {

    private final InventoryRepository inventoryRepository;
    private final BranchRepository branchRepository;
    private final ProductRepository productRepository;
    private final SecurityUtil securityUtil;
    private final com.tamdao.service.UserService userService;

    @Override
    @Transactional
    public InventoryDTO createInventory(InventoryDTO dto) {
        validateInventoryRequest(dto);
        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found"));
        securityUtil.checkBranchAccess(branch);
        Product product = productRepository.findById(dto.getProductId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found"));
        validateProductBelongsToBranch(product, branch);

        List<Inventory> existingInventories = inventoryRepository
                .findAllByBranchIdAndProductId(dto.getBranchId(), dto.getProductId());

        if (!existingInventories.isEmpty()) {
            Inventory inventory = existingInventories.get(0);
            int totalQuantity = existingInventories.stream()
                    .mapToInt(existing -> existing.getQuantity() == null ? 0 : existing.getQuantity())
                    .sum();
            inventory.setQuantity(totalQuantity + dto.getQuantity());

            for (Inventory duplicate : existingInventories.subList(1, existingInventories.size())) {
                inventoryRepository.deleteDuplicateById(duplicate.getId());
            }

            return InventoryMapper.toDto(inventoryRepository.save(inventory));
        }

        Inventory inventory = InventoryMapper.toEntity(dto, branch, product);
        return InventoryMapper.toDto(inventoryRepository.save(inventory));
    }

    @Override
    @Transactional
    public InventoryDTO updateInventory(Long id, InventoryDTO dto) {
        validateInventoryRequest(dto);
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found"));
        securityUtil.checkBranchAccess(inventory.getBranch());

        if (dto.getBranchId() != null && !dto.getBranchId().equals(inventory.getBranch().getId())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Inventory cannot be moved to another branch");
        }
        if (dto.getProductId() != null && !dto.getProductId().equals(inventory.getProduct().getId())) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST, "Inventory product cannot be changed");
        }

        inventory.setQuantity(dto.getQuantity());
        return InventoryMapper.toDto(inventoryRepository.save(inventory));
    }

    @Override
    public void deleteInventory(Long id) {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found"));

        securityUtil.checkBranchAccess(inventory.getBranch());

        inventory.setDeletedBy(userService.getCurrentUser().getId());
        inventoryRepository.delete(inventory);
    }

    @Override
    public InventoryDTO getInventoryById(Long id) {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found"));
        securityUtil.checkBranchAccess(inventory.getBranch());

        return InventoryMapper.toDto(inventory);
    }

    @Override
    public List<InventoryDTO> getInventoryByBranch(Long branchId) {
        Branch branch = branchRepository.findById(branchId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found"));
        securityUtil.checkBranchAccess(branch);
        return inventoryRepository.findByBranchId(branchId)
                .stream()
                .map(InventoryMapper::toDto)
                .collect(Collectors.toList());
    }

    @Override
    public InventoryDTO getInventoryByProductId(Long productId) {
        Inventory inventory = inventoryRepository.findByProductId(productId);
        if (inventory == null) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found for product id " + productId);
        }
        securityUtil.checkBranchAccess(inventory.getBranch());
        return InventoryMapper.toDto(inventory);
    }

    private void validateInventoryRequest(InventoryDTO dto) {
        if (dto == null || dto.getBranchId() == null || dto.getProductId() == null
                || dto.getQuantity() == null || dto.getQuantity() < 0) {
            throw new BusinessException(ErrorCode.INVALID_REQUEST,
                    "Branch, product and a non-negative quantity are required");
        }
    }

    private void validateProductBelongsToBranch(Product product, Branch branch) {
        if (product.getStore() == null || branch.getStore() == null
                || !product.getStore().getId().equals(branch.getStore().getId())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED,
                    "Product does not belong to this branch's store");
        }
    }
}
