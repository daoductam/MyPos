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
        Branch branch = branchRepository.findById(dto.getBranchId())
                .orElseThrow(() -> new BusinessException(ErrorCode.BRANCH_NOT_FOUND, "Branch not found"));
        Product product = productRepository.findById(dto.getProductId())
                .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND, "Product not found"));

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
    public InventoryDTO updateInventory(Long id, InventoryDTO dto) {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found"));

        inventory.setQuantity(dto.getQuantity());
        return InventoryMapper.toDto(inventoryRepository.save(inventory));
    }

    @Override
    public void deleteInventory(Long id) {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found"));

        securityUtil.checkAuthority(inventory);

        inventory.setDeletedBy(userService.getCurrentUser().getId());
        inventoryRepository.delete(inventory);
    }

    @Override
    public InventoryDTO getInventoryById(Long id) {
        Inventory inventory = inventoryRepository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND, "Inventory not found"));

        return InventoryMapper.toDto(inventory);
    }

    @Override
    public List<InventoryDTO> getInventoryByBranch(Long branchId) {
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
        return InventoryMapper.toDto(inventory);
    }
}
