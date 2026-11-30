package com.nicolas.orders.service;

import com.nicolas.orders.dto.MenuItemRequest;
import com.nicolas.orders.dto.MenuItemResponse;
import com.nicolas.orders.exception.MenuItemInUseException;
import com.nicolas.orders.exception.MenuItemNotFoundException;
import com.nicolas.orders.model.MenuItem;
import com.nicolas.orders.repository.MenuItemRepository;
import com.nicolas.orders.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class MenuItemService {

    private final MenuItemRepository menuItemRepository;
    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public List<MenuItemResponse> findAll() {
        return menuItemRepository.findAll().stream()
                .map(MenuItemResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public MenuItemResponse findById(UUID id) {
        return MenuItemResponse.from(getMenuItem(id));
    }

    @Transactional
    public MenuItemResponse create(MenuItemRequest request) {
        MenuItem menuItem = new MenuItem(request.name(), request.price());
        return MenuItemResponse.from(menuItemRepository.save(menuItem));
    }

    @Transactional
    public MenuItemResponse update(UUID id, MenuItemRequest request) {
        MenuItem menuItem = getMenuItem(id);
        menuItem.update(request.name(), request.price());
        return MenuItemResponse.from(menuItem);
    }

    @Transactional
    public void delete(UUID id) {
        MenuItem menuItem = getMenuItem(id);
        if (orderRepository.existsByMenuItemId(id)) {
            throw new MenuItemInUseException(id);
        }
        menuItemRepository.delete(menuItem);
    }

    private MenuItem getMenuItem(UUID id) {
        return menuItemRepository.findById(id)
                .orElseThrow(() -> new MenuItemNotFoundException(id));
    }
}
