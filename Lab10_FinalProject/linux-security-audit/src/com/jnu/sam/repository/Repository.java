package com.jnu.sam.repository;

import java.util.List;
import java.util.Optional;

/**
 * 通用仓储接口。
 *
 * <p>通过接口隔离业务层与存储实现：当前提供基于内存的实现，
 * 后续接入 MySQL 时只需新增实现类，业务代码无需修改。</p>
 *
 * @param <T> 实体类型
 */
public interface Repository<T> {

    T save(T entity);

    Optional<T> findById(String id);

    List<T> findAll();

    boolean deleteById(String id);

    long count();
}
