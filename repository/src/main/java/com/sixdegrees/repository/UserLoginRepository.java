package com.sixdegrees.repository;

import com.sixdegrees.entity.UserLogin;

public interface UserLoginRepository {

    boolean existsByUserId(String userId);

    boolean isActive(long id);

    UserLogin findActiveByUserId(String userId);

    void insert(UserLogin userLogin);

    int updatePasswordByUserId(String userId, String password);
}
