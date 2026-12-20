package com.msoft.mbi.data.services;

import com.msoft.mbi.data.api.dtos.indicators.CommentDTO;

import java.util.List;

public interface AnalysisCommentService {

    List<CommentDTO> findByAnalysisId(int analysisId);

    CommentDTO create(int analysisId, String text);

    CommentDTO update(int analysisId, int commentId, String text);

    void delete(int analysisId, int commentId);
}
