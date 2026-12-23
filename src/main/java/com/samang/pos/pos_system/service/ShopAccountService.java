package com.samang.pos.pos_system.service;

import com.samang.pos.pos_system.dto.shop.ShopAccountDTO;
import com.samang.pos.pos_system.dto.shop.ShopLoginDTO;
import com.samang.pos.pos_system.dto.shop.ShopRegisterDTO;
import com.samang.pos.pos_system.dto.shop.ShopSessionDTO;

public interface ShopAccountService {
    ShopSessionDTO register(ShopRegisterDTO request);

    ShopSessionDTO login(ShopLoginDTO request);

    ShopAccountDTO get(Long accountId);

    ShopAccountDTO rename(Long accountId, String name);

    void changePassword(Long accountId, String currentPassword, String newPassword);
}
