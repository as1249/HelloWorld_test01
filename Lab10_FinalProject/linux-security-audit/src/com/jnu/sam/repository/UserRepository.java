package com.jnu.sam.repository;

import com.jnu.sam.domain.SysUser;

import java.util.Optional;

/**
 * 用户仓储。
 */
public class UserRepository extends AbstractInMemoryRepository<SysUser> {

    public UserRepository() {
        super(SysUser::getId);
    }

    public Optional<SysUser> findByUsername(String username) {
        if (username == null) {
            return Optional.empty();
        }
        for (SysUser user : findAll()) {
            if (user.getUsername().equalsIgnoreCase(username.trim())) {
                return Optional.of(user);
            }
        }
        return Optional.empty();
    }

    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }
}
