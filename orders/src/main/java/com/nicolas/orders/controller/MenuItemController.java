package com.nicolas.orders.controller;

import com.nicolas.orders.dto.MenuItemRequest;
import com.nicolas.orders.dto.MenuItemResponse;
import com.nicolas.orders.service.MenuItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/menu-items")
@RequiredArgsConstructor
public class MenuItemController {

    private final MenuItemService menuItemService;

    @GetMapping
    @ResponseStatus(HttpStatus.OK)
    public List<MenuItemResponse> findAll() {
        return menuItemService.findAll();
    }

    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public MenuItemResponse findById(@PathVariable UUID id) {
        return menuItemService.findById(id);
    }

    @PostMapping
    public ResponseEntity<MenuItemResponse> create(@RequestBody @Valid MenuItemRequest request) {
        MenuItemResponse response = menuItemService.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.id())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public MenuItemResponse update(@PathVariable UUID id, @RequestBody @Valid MenuItemRequest request) {
        return menuItemService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        menuItemService.delete(id);
    }
}
