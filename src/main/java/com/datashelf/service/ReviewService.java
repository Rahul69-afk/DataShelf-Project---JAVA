package com.datashelf.service;

import java.util.Optional;

import com.datashelf.config.Db;
import com.datashelf.dao.DatasetDao;
import com.datashelf.dao.ReviewDao;
import com.datashelf.exception.ConflictException;
import com.datashelf.exception.NotFoundException;
import com.datashelf.exception.ValidationException;
import com.datashelf.model.Dataset;
import com.datashelf.model.Page;
import com.datashelf.model.Review;
import com.datashelf.model.User;
import org.springframework.stereotype.Service;

/**
 * Ratings and reviews.
 *
 * <p>A unique key on (user_id, dataset_id) guarantees one rating per member per dataset.
 * The dataset's average is recomputed with a single UPDATE ... SELECT inside the same
 * transaction, so the number shown on the card can never disagree with the review rows.</p>
 */
@Service
public class ReviewService {

    private final Db db;
    private final ReviewDao reviewDao;
    private final DatasetDao datasetDao;

    public ReviewService(Db db, ReviewDao reviewDao, DatasetDao datasetDao) {
        this.db = db;
        this.reviewDao = reviewDao;
        this.datasetDao = datasetDao;
    }

    public Page<Review> list(long datasetId, int page, int size) {
        requireApproved(datasetId);
        int pageSize = size <= 0 ? 10 : Math.min(size, 50);
        int pageNumber = Math.max(1, page);
        return db.read(connection -> {
            long total = reviewDao.count(connection, datasetId);
            return new Page<>(reviewDao.findPage(connection, datasetId, pageSize,
                    (pageNumber - 1) * pageSize), pageNumber, pageSize, total);
        });
    }

    public Optional<Review> myReview(long datasetId, User user) {
        return db.read(connection -> reviewDao.findByUserAndDataset(connection, user.id(), datasetId));
    }

    public Review add(long datasetId, User user, Integer rating, String reviewText) {
        requireApproved(datasetId);
        int value = requireRating(rating);
        String text = cleanText(reviewText);
        return db.inTransaction(connection -> {
            if (reviewDao.findByUserAndDataset(connection, user.id(), datasetId).isPresent()) {
                throw new ConflictException(
                        "You already reviewed this dataset. Edit your existing review instead.");
            }
            long id = reviewDao.insert(connection, datasetId, user.id(), value, text);
            refreshRating(connection, datasetId);
            return reviewDao.findById(connection, id)
                    .orElseThrow(() -> new IllegalStateException("Review disappeared after insert"));
        });
    }

    public Review update(long datasetId, User user, Integer rating, String reviewText) {
        int value = requireRating(rating);
        String text = cleanText(reviewText);
        return db.inTransaction(connection -> {
            boolean updated = reviewDao.update(connection, datasetId, user.id(), value, text);
            if (!updated) {
                throw new NotFoundException("You have not reviewed this dataset yet. POST a review first.");
            }
            refreshRating(connection, datasetId);
            return reviewDao.findByUserAndDataset(connection, user.id(), datasetId).orElseThrow();
        });
    }

    public void delete(long datasetId, User user) {
        db.inTransaction(connection -> {
            boolean deleted = reviewDao.delete(connection, datasetId, user.id());
            if (!deleted) {
                throw new NotFoundException("You have not reviewed this dataset.");
            }
            refreshRating(connection, datasetId);
            return null;
        });
    }

    public void adminDelete(long reviewId) {
        db.inTransaction(connection -> {
            Review review = reviewDao.findById(connection, reviewId)
                    .orElseThrow(() -> new NotFoundException("Review " + reviewId + " was not found."));
            reviewDao.deleteById(connection, reviewId);
            refreshRating(connection, review.datasetId());
            return null;
        });
    }

    /**
     * Recomputes datasets.rating_avg / rating_count from the review rows inside the current
     * transaction, so the average shown on every card always matches the reviews.
     */
    private void refreshRating(java.sql.Connection connection, long datasetId)
            throws java.sql.SQLException {
        java.util.List<Integer> ratings = reviewDao.findRatings(connection, datasetId);
        datasetDao.updateRating(connection, datasetId,
                com.datashelf.util.Ratings.round2(com.datashelf.util.Ratings.average(ratings)),
                ratings.size());
    }

    private void requireApproved(long datasetId) {
        Dataset dataset = db.read(connection -> datasetDao.requireById(connection, datasetId));
        if (!"APPROVED".equals(dataset.status())) {
            throw new NotFoundException("Dataset " + datasetId + " was not found.");
        }
    }

    private int requireRating(Integer rating) {
        if (rating == null) {
            throw new ValidationException("Rating is required (1-5).");
        }
        if (rating < 1 || rating > 5) {
            throw new ValidationException("Rating must be between 1 and 5.");
        }
        return rating;
    }

    private String cleanText(String reviewText) {
        String text = reviewText == null ? "" : reviewText.trim();
        if (text.length() > 1000) {
            throw new ValidationException("A review can be at most 1000 characters long.");
        }
        return text;
    }
}
