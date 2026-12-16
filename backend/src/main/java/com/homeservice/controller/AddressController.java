package com.homeservice.controller;

import com.homeservice.common.ApiResponse;
import com.homeservice.dto.request.AddressRequest;
import com.homeservice.dto.response.AddressResponse;
import com.homeservice.security.AuthUser;
import com.homeservice.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 客户地址簿：本人地址的增删改查与默认地址维护。 */
@RestController
@RequestMapping("/api/v1/addresses")
@Profile("!standalone")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    public ApiResponse<List<AddressResponse>> list(@AuthenticationPrincipal AuthUser user) {
        return ApiResponse.ok(addressService.listMine(user.id()));
    }

    @PostMapping
    public ApiResponse<AddressResponse> create(@AuthenticationPrincipal AuthUser user,
                                               @Valid @RequestBody AddressRequest request) {
        return ApiResponse.ok(addressService.create(user.id(), request));
    }

    @PutMapping("/{id}")
    public ApiResponse<AddressResponse> update(@AuthenticationPrincipal AuthUser user, @PathVariable Long id,
                                               @Valid @RequestBody AddressRequest request) {
        return ApiResponse.ok(addressService.update(user.id(), id, request));
    }

    @PatchMapping("/{id}/default")
    public ApiResponse<AddressResponse> setDefault(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return ApiResponse.ok(addressService.setDefault(user.id(), id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        addressService.delete(user.id(), id);
        return ApiResponse.ok();
    }
}
