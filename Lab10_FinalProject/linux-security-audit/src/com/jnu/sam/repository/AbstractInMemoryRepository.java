package com.jnu.sam.repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 基于 {@link ConcurrentHashMap} 的内存仓储基类。
 *
 * <p>实验阶段用于快速验证业务逻辑；生产环境替换为 MyBatis/JPA 实现时，
 * 只需保持 {@link Repository} 语义一致。</p>
 *
 * @param <T> 实体类型
 */
public abstract class AbstractInMemoryRepository<T> implements Repository<T> {

    private final Map<String, T> store = new ConcurrentHashMap<String, T>();
    private final Function<T, String> idGetter;

    protected AbstractInMemoryRepository(Function<T, String> idGetter) {
        this.idGetter = idGetter;
    }

    @Override
    public T save(T entity) {
        if (entity == null) {
            throw new IllegalArgumentException("保存的实体不能为空");
        }
        store.put(idGetter.apply(entity), entity);
        return entity;
    }

    @Override
    public Optional<T> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<T> findAll() {
        return new ArrayList<T>(store.values());
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && store.remove(id) != null;
    }

    @Override
    public long count() {
        return store.size();
    }

    public void clear() {
        store.clear();
    }

    protected List<T> filter(Predicate<T> predicate) {
        List<T> result = new ArrayList<T>();
        for (T entity : store.values()) {
            if (predicate.test(entity)) {
                result.add(entity);
            }
        }
        return result;
    }
}
