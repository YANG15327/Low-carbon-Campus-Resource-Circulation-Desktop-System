package com.campus.recycle.dao;

import com.campus.recycle.model.Review;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * 信用评价数据访问对象。
 */
public class ReviewDao extends DaoSupport {

    public int insert(Review review) {
        return insert(
                "INSERT INTO review (flow_record_id, reviewer_id, reviewee_id, rating, comment) "
                        + "VALUES (?, ?, ?, ?, ?)",
                ps -> {
                    ps.setInt(1, review.getFlowRecordId());
                    ps.setInt(2, review.getReviewerId());
                    ps.setInt(3, review.getRevieweeId());
                    ps.setInt(4, review.getRating());
                    setNullableString(ps, 5, review.getComment());
                });
    }

    public Optional<Review> findById(int id) {
        return queryOptional(
                "SELECT * FROM review WHERE id = ?",
                ps -> ps.setInt(1, id),
                this::mapRow);
    }

    public Optional<Review> findByFlowAndReviewer(int flowId, int reviewerId) {
        return queryOptional(
                "SELECT * FROM review WHERE flow_record_id = ? AND reviewer_id = ? LIMIT 1",
                ps -> {
                    ps.setInt(1, flowId);
                    ps.setInt(2, reviewerId);
                },
                this::mapRow);
    }

    public List<Review> findByFlow(int flowId) {
        return queryList(
                "SELECT * FROM review WHERE flow_record_id = ? ORDER BY id",
                ps -> ps.setInt(1, flowId),
                this::mapRow);
    }

    /** 某用户收到的评价，按时间倒序。 */
    public List<Review> findByReviewee(int userId) {
        return queryList(
                "SELECT * FROM review WHERE reviewee_id = ? ORDER BY created_at DESC, id DESC",
                ps -> ps.setInt(1, userId),
                this::mapRow);
    }

    /** 某用户收到的平均评分；无评价时返回 0。 */
    public double averageRating(int userId) {
        return queryOptional(
                "SELECT COALESCE(AVG(rating), 0) FROM review WHERE reviewee_id = ?",
                ps -> ps.setInt(1, userId),
                rs -> rs.getDouble(1)).orElse(0.0);
    }

    private Review mapRow(ResultSet rs) throws SQLException {
        return new Review(
                rs.getInt("id"),
                rs.getInt("flow_record_id"),
                rs.getInt("reviewer_id"),
                rs.getInt("reviewee_id"),
                rs.getInt("rating"),
                rs.getString("comment"),
                parseDateTime(rs.getString("created_at")));
    }
}
