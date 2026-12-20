package com.msoft.mbi.data.services.impl;

import com.msoft.mbi.data.api.dtos.indicators.CommentDTO;
import com.msoft.mbi.data.repositories.BICommentsRepository;
import com.msoft.mbi.data.repositories.BIUserRepository;
import com.msoft.mbi.data.security.AccessPolicy;
import com.msoft.mbi.data.services.AnalysisCommentService;
import com.msoft.mbi.data.services.BIUserService;
import com.msoft.mbi.model.BICommentsEntity;
import com.msoft.mbi.model.BICommentsPK;
import com.msoft.mbi.model.BIIndEntity;
import com.msoft.mbi.model.BIUserEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class AnalysisCommentServiceImpl implements AnalysisCommentService {

    private static final int MAX_LENGTH = 2000;

    private final BICommentsRepository comments;
    private final BIUserRepository users;
    private final BIUserService userService;
    private final AccessPolicy access;
    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<CommentDTO> findByAnalysisId(int analysisId) {
        access.requireIndicator(analysisId, false);
        return toDTOs(comments.findByIndicatorIdOrderByCreatedAtAsc(analysisId));
    }

    @Override
    @Transactional
    public CommentDTO create(int analysisId, String text) {
        BIIndEntity analysis = access.requireIndicator(analysisId, false);
        String comment = validate(text);
        // Serialize the composite-key allocation per analysis.
        entityManager.lock(analysis, LockModeType.PESSIMISTIC_WRITE);
        Integer max = comments.maximumId(analysisId);

        BICommentsEntity entity = new BICommentsEntity();
        entity.setId(max == null ? 1 : max + 1);
        entity.setIndicatorId(analysisId);
        entity.setUserId(userService.getCurrentUserId());
        entity.setComment(comment);

        return toDTOs(List.of(comments.saveAndFlush(entity))).get(0);
    }

    @Override
    @Transactional
    public CommentDTO update(int analysisId, int commentId, String text) {
        access.requireIndicator(analysisId, false);
        BICommentsEntity entity = find(analysisId, commentId);
        requireOwnerOrAdmin(entity);
        entity.setComment(validate(text));
        return toDTOs(List.of(comments.saveAndFlush(entity))).get(0);
    }

    @Override
    @Transactional
    public void delete(int analysisId, int commentId) {
        access.requireIndicator(analysisId, false);
        BICommentsEntity entity = find(analysisId, commentId);
        requireOwnerOrAdmin(entity);
        comments.delete(entity);
    }

    private BICommentsEntity find(int analysisId, int commentId) {
        BICommentsPK id = new BICommentsPK();
        id.setId(commentId);
        id.setIndicatorId(analysisId);
        return comments.findById(id)
                .orElseThrow(() -> new jakarta.persistence.EntityNotFoundException(
                        "Comment not found: indicator " + analysisId + ", comment " + commentId));
    }

    private void requireOwnerOrAdmin(BICommentsEntity entity) {
        if (entity.getUserId() == userService.getCurrentUserId()) {
            return;
        }
        // Throws AccessDenied for non-admins.
        access.requireAdmin();
    }

    private List<CommentDTO> toDTOs(List<BICommentsEntity> entities) {
        Set<Integer> userIds = entities.stream().map(BICommentsEntity::getUserId).collect(Collectors.toSet());
        Map<Integer, String> names = new HashMap<>();
        if (!userIds.isEmpty()) {
            for (BIUserEntity user : users.findAllById(userIds)) {
                names.put(user.getId(), displayName(user));
            }
        }
        return entities.stream()
                .map(entity -> new CommentDTO(
                        entity.getId(),
                        entity.getIndicatorId(),
                        entity.getUserId(),
                        names.getOrDefault(entity.getUserId(), "User " + entity.getUserId()),
                        entity.getComment(),
                        entity.getCreatedAt(),
                        entity.getUpdatedAt()))
                .toList();
    }

    private static String displayName(BIUserEntity user) {
        String name = Stream.of(user.getFirstName(), user.getLastName())
                .filter(Objects::nonNull)
                .filter(part -> !part.isBlank())
                .collect(Collectors.joining(" "));
        return name.isBlank() ? user.getEmail() : name;
    }

    private static String validate(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("The comment is required");
        }
        String trimmed = text.trim();
        if (trimmed.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("The comment must have at most " + MAX_LENGTH + " characters");
        }
        return trimmed;
    }
}
