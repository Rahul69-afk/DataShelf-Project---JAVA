package com.datashelf.service;

import java.util.List;

import com.datashelf.config.Db;
import com.datashelf.dao.CategoryDao;
import com.datashelf.exception.ConflictException;
import com.datashelf.exception.NotFoundException;
import com.datashelf.exception.ValidationException;
import com.datashelf.model.Category;
import org.springframework.stereotype.Service;

/** Categories are created by admins and used by the upload form. */
@Service
public class CategoryService {

    private final Db db;
    private final CategoryDao categoryDao;

    public CategoryService(Db db, CategoryDao categoryDao) {
        this.db = db;
        this.categoryDao = categoryDao;
    }

    public List<Category> list() {
        return db.read(categoryDao::findAll);
    }

    public Category create(String nameRaw, String descriptionRaw) {
        String name = nameRaw == null ? "" : nameRaw.trim();
        if (name.length() < 2 || name.length() > 60) {
            throw new ValidationException("Category name must be 2-60 characters long.");
        }
        String description = descriptionRaw == null ? "" : descriptionRaw.trim();
        if (description.length() > 255) {
            throw new ValidationException("Category description must be at most 255 characters.");
        }
        return db.inTransaction(connection -> {
            if (categoryDao.findByName(connection, name).isPresent()) {
                throw new ConflictException("Category '" + name + "' already exists.");
            }
            long id = categoryDao.insert(connection, name, description.isEmpty() ? null : description);
            return categoryDao.findById(connection, id).orElseThrow();
        });
    }

    public void update(long id, String nameRaw, String descriptionRaw) {
        String name = nameRaw == null ? "" : nameRaw.trim();
        if (name.length() < 2 || name.length() > 60) {
            throw new ValidationException("Category name must be 2-60 characters long.");
        }
        String description = descriptionRaw == null ? "" : descriptionRaw.trim();
        db.inTransaction(connection -> {
            categoryDao.findById(connection, id)
                    .orElseThrow(() -> new NotFoundException("Category " + id + " was not found."));
            categoryDao.update(connection, id, name, description.isEmpty() ? null : description);
            return null;
        });
    }

    public void delete(long id) {
        db.inTransaction(connection -> {
            categoryDao.findById(connection, id)
                    .orElseThrow(() -> new NotFoundException("Category " + id + " was not found."));
            categoryDao.delete(connection, id);
            return null;
        });
    }
}
