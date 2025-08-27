package util;

import annotations.Entity;
import exception.ORMException;
import java.io.File;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

public class PackageScanner {

    public List<Class<?>> scanForEntities(String packageName) {
        List<Class<?>> entities = new ArrayList<>();
        try {
            String path = packageName.replace('.', '/');
            ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
            URL resource = classLoader.getResource(path);

            if (resource == null) {
                throw new ORMException("Package not found: " + packageName);
            }

            File directory = new File(resource.getFile());
            if (directory.exists()) {
                scanDirectory(directory, packageName, entities);
            }
        } catch (Exception e) {
            throw new ORMException("Error scanning package: " + packageName, e);
        }
        return entities;
    }

    private void scanDirectory(File directory, String packageName, List<Class<?>> entities) {
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isDirectory()) {
                    scanDirectory(file, packageName + "." + file.getName(), entities);
                } else if (file.getName().endsWith(".class")) {
                    String className = packageName + '.' + file.getName().substring(0, file.getName().length() - 6);
                    try {
                        Class<?> clazz = Class.forName(className);
                        if (clazz.isAnnotationPresent(Entity.class)) {
                            entities.add(clazz);
                        }
                    } catch (ClassNotFoundException e) {
                        // Skip classes that can't be loaded
                    }
                }
            }
        }
    }
}