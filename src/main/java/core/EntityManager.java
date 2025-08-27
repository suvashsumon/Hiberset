package core;

import annotations.Entity;
import exception.ORMException;
import repository.BaseRepository;
import util.PackageScanner;
import javax.sql.DataSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class EntityManager {
    private final DataSource dataSource;
    private final PackageScanner scanner;
    private final Map<Class<?>, BaseRepository<?, ?>> repositories;

    public EntityManager(DataSource dataSource) {
        this.dataSource = dataSource;
        this.scanner = new PackageScanner();
        this.repositories = new HashMap<>();
    }

    public void scanPackage(String packageName) {
        List<Class<?>> entities = scanner.scanForEntities(packageName);

        for (Class<?> entityClass : entities) {
            if (!repositories.containsKey(entityClass)) {
                BaseRepository<?, ?> repository = new BaseRepository<>(dataSource, entityClass);
                repositories.put(entityClass, repository);
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <T, ID> BaseRepository<T, ID> getRepository(Class<T> entityClass) {
        if (!entityClass.isAnnotationPresent(Entity.class)) {
            throw new ORMException("Class is not an entity: " + entityClass.getSimpleName());
        }

        BaseRepository<?, ?> repository = repositories.get(entityClass);
        if (repository == null) {
            repository = new BaseRepository<>(dataSource, entityClass);
            repositories.put(entityClass, repository);
        }

        return (BaseRepository<T, ID>) repository;
    }
}