package com.datashelf.service;

import java.util.List;

import com.datashelf.config.Db;
import com.datashelf.dao.TagDao;
import com.datashelf.model.Tag;
import org.springframework.stereotype.Service;

/** Tags are created implicitly when a dataset is uploaded with them. */
@Service
public class TagService {

    private final Db db;
    private final TagDao tagDao;

    public TagService(Db db, TagDao tagDao) {
        this.db = db;
        this.tagDao = tagDao;
    }

    public List<Tag> list() {
        return db.read(tagDao::findAll);
    }

    public void delete(long id) {
        db.inTransaction(connection -> {
            if (!tagDao.deleteById(connection, id)) {
                throw new com.datashelf.exception.NotFoundException("Tag " + id + " was not found.");
            }
            return null;
        });
    }

    public List<String> suggest(String query) {
        String clean = query == null ? "" : query.trim();
        if (clean.isEmpty()) {
            return List.of();
        }
        return db.read(connection -> tagDao.suggest(connection, clean, 8));
    }
}
