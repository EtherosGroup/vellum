package cn.etheros.vellum.repository;

import java.util.List;
import java.util.Optional;

/** 基础 CRUD，派生查询写在子接口如 findByPlayerName */
public interface Repository<T, ID> {

    T save(T entity);

    Optional<T> findById(ID id);

    List<T> findAll();

    boolean deleteById(ID id);

    long count();
}
