package com.homeservice.dto.response;

import com.homeservice.entity.UserAddress;

import java.time.LocalDateTime;

/** 地址簿响应。 */
public record AddressResponse(
        Long id,
        String contactName,
        String contactPhone,
        String region,
        String detail,
        Boolean isDefault,
        String remark,
        LocalDateTime createdAt
) {

    public static AddressResponse from(UserAddress address) {
        return new AddressResponse(address.getId(), address.getContactName(), address.getContactPhone(),
                address.getRegion(), address.getDetail(), address.getIsDefault(), address.getRemark(),
                address.getCreatedAt());
    }
}
