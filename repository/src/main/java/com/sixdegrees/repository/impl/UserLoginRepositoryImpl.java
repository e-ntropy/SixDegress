package com.sixdegrees.repository.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.sixdegrees.entity.UserLogin;
import com.sixdegrees.mapper.UserLoginMapper;
import com.sixdegrees.repository.UserLoginRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
@RequiredArgsConstructor
public class UserLoginRepositoryImpl implements UserLoginRepository {

    private final UserLoginMapper userLoginMapper;

    @Override
    public boolean existsByUserId(String userId) {
        Long count = userLoginMapper.selectCount(
                Wrappers.<UserLogin>lambdaQuery().eq(UserLogin::getUserId, userId)
        );
        return count != null && count > 0;
    }

    @Override
    public boolean isActive(long id) {
        return userLoginMapper.selectCount(Wrappers.<UserLogin>lambdaQuery()
                .eq(UserLogin::getId, id)
                .eq(UserLogin::getDeleted, UserLogin.ACTIVE)) > 0;
    }

    @Override
    public UserLogin findActiveByUserId(String userId) {
        return userLoginMapper.selectOne(
                Wrappers.<UserLogin>lambdaQuery()
                        .eq(UserLogin::getUserId, userId)
                        .eq(UserLogin::getDeleted, UserLogin.ACTIVE)
        );
    }

    @Override
    public void insert(UserLogin userLogin) {
        userLoginMapper.insert(userLogin);
    }

    @Override
    public int updatePasswordByUserId(String userId, String password) {
        return userLoginMapper.update(
                null,
                Wrappers.<UserLogin>lambdaUpdate()
                        .set(UserLogin::getPassword, password)
                        .set(UserLogin::getUpdateTime, Instant.now())
                        .eq(UserLogin::getUserId, userId)
                        .eq(UserLogin::getDeleted, UserLogin.ACTIVE)
        );
    }
}
