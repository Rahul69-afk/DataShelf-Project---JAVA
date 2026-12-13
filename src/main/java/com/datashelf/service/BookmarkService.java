package com.datashelf.service;

import java.util.List;

import com.datashelf.config.Db;
import com.datashelf.dao.BookmarkDao;
import com.datashelf.dao.DatasetDao;
import com.datashelf.exception.NotFoundException;
import com.datashelf.model.Dataset;
import com.datashelf.model.User;
import org.springframework.stereotype.Service;

/** Favourites: a member can bookmark any approved dataset once. */
@Service
public class BookmarkService {

    private final Db db;
    private final BookmarkDao bookmarkDao;
    private final DatasetDao datasetDao;

    public BookmarkService(Db db, BookmarkDao bookmarkDao, DatasetDao datasetDao) {
        this.db = db;
        this.bookmarkDao = bookmarkDao;
        this.datasetDao = datasetDao;
    }

    public List<Dataset> list(User user) {
        return db.read(connection -> datasetDao.findBookmarked(connection, user.id()));
    }

    /** Idempotent: bookmarking twice keeps a single bookmark. */
    public boolean add(long datasetId, User user) {
        Dataset dataset = db.read(connection -> datasetDao.requireById(connection, datasetId));
        if (!"APPROVED".equals(dataset.status())) {
            throw new NotFoundException("Dataset " + datasetId + " was not found.");
        }
        return db.inTransaction(connection -> bookmarkDao.add(connection, user.id(), datasetId));
    }

    public boolean remove(long datasetId, User user) {
        return db.inTransaction(connection -> bookmarkDao.remove(connection, user.id(), datasetId));
    }
}
