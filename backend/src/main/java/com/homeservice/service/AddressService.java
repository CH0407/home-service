package com.homeservice.service;

import com.homeservice.common.BizException;
import com.homeservice.dto.request.AddressRequest;
import com.homeservice.dto.response.AddressResponse;
import com.homeservice.entity.UserAddress;
import com.homeservice.entity.enums.OrderStatus;
import com.homeservice.repository.ServiceOrderRepository;
import com.homeservice.repository.UserAddressRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * 客户地址簿：本人增删改查与默认地址维护。
 *
 * <p>同一用户最多保留 20 条地址；任意时刻最多一条默认地址，
 * 第一条地址自动设为默认，删除默认地址后自动把剩余第一条提升为默认。</p>
 */
@Service
@Profile("!standalone")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AddressService {

    private static final int MAX_ADDRESSES = 20;
    /** 仍可能需要上门的进行中订单状态；历史订单已保存地址快照，不再阻止删除地址簿。 */
    private static final Set<OrderStatus> ACTIVE_ORDER_STATUSES =
            Set.of(OrderStatus.PENDING_CONFIRM, OrderStatus.CONFIRMED, OrderStatus.IN_SERVICE,
                    OrderStatus.COMPLETION_PENDING);

    private final UserAddressRepository addressRepository;
    private final ServiceOrderRepository orderRepository;

    public List<AddressResponse> listMine(Long userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId).stream()
                .map(AddressResponse::from)
                .toList();
    }

    @Transactional(rollbackFor = Exception.class)
    public AddressResponse create(Long userId, AddressRequest request) {
        List<UserAddress> existing = addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId);
        if (existing.size() >= MAX_ADDRESSES) {
            throw new BizException(10001, "地址数量已达上限（" + MAX_ADDRESSES + " 条）", HttpStatus.BAD_REQUEST);
        }
        UserAddress address = new UserAddress();
        address.setUserId(userId);
        apply(address, request);
        // 第一条地址自动设为默认，避免用户下单时没有默认地址可选
        boolean makeDefault = Boolean.TRUE.equals(request.isDefault()) || existing.isEmpty();
        if (makeDefault) {
            clearDefault(existing);
        }
        address.setIsDefault(makeDefault);
        return AddressResponse.from(addressRepository.save(address));
    }

    @Transactional(rollbackFor = Exception.class)
    public AddressResponse update(Long userId, Long id, AddressRequest request) {
        UserAddress address = findOwned(userId, id);
        apply(address, request);
        if (Boolean.TRUE.equals(request.isDefault())) {
            clearDefault(addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId).stream()
                    .filter(other -> !other.getId().equals(id))
                    .toList());
            address.setIsDefault(true);
        }
        return AddressResponse.from(addressRepository.save(address));
    }

    @Transactional(rollbackFor = Exception.class)
    public AddressResponse setDefault(Long userId, Long id) {
        UserAddress target = findOwned(userId, id);
        List<UserAddress> all = addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId);
        clearDefault(all.stream().filter(other -> !other.getId().equals(id)).toList());
        target.setIsDefault(true);
        return AddressResponse.from(addressRepository.save(target));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long id) {
        UserAddress address = findOwned(userId, id);
        // 仅阻止仍有进行中订单引用的地址；历史订单依赖地址快照展示，可解除引用后删除
        if (orderRepository.existsByAddressIdAndStatusIn(id, ACTIVE_ORDER_STATUSES)) {
            throw new BizException(160001, "该地址存在进行中的订单，无法删除", HttpStatus.CONFLICT);
        }
        orderRepository.detachAddress(id);
        boolean wasDefault = Boolean.TRUE.equals(address.getIsDefault());
        addressRepository.delete(address);
        if (wasDefault) {
            List<UserAddress> remaining = addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId).stream()
                    .filter(other -> !other.getId().equals(id))
                    .toList();
            if (!remaining.isEmpty()) {
                UserAddress promoted = remaining.get(0);
                promoted.setIsDefault(true);
                addressRepository.save(promoted);
            }
        }
    }

    // ------------------------------------------------------------------
    // 内部方法
    // ------------------------------------------------------------------

    private UserAddress findOwned(Long userId, Long id) {
        return addressRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new BizException(40400, "地址不存在", HttpStatus.NOT_FOUND));
    }

    private void apply(UserAddress address, AddressRequest request) {
        address.setContactName(request.contactName().trim());
        address.setContactPhone(request.contactPhone().trim());
        address.setRegion(request.region().trim());
        address.setDetail(request.detail().trim());
        address.setRemark(request.remark() == null || request.remark().isBlank() ? null : request.remark().trim());
    }

    private void clearDefault(List<UserAddress> addresses) {
        boolean changed = false;
        for (UserAddress address : addresses) {
            if (Boolean.TRUE.equals(address.getIsDefault())) {
                address.setIsDefault(false);
                changed = true;
            }
        }
        if (changed) {
            addressRepository.saveAll(addresses);
        }
    }
}
