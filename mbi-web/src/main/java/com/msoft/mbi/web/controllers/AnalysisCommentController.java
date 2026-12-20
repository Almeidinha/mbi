package com.msoft.mbi.web.controllers;

import com.msoft.mbi.data.api.data.inputs.CommentInput;
import com.msoft.mbi.data.api.dtos.indicators.CommentDTO;
import com.msoft.mbi.data.services.AnalysisCommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "Analysis Comments", description = "Comments attached to an analysis")
@RestController
@RequestMapping("/api/v1/analysis/{analysisId}/comments")
@RequiredArgsConstructor
public class AnalysisCommentController {

    private final AnalysisCommentService commentService;

    @GetMapping
    @Operation(summary = "List comments", description = "Lists the comments of an analysis, oldest first")
    @ApiResponse(responseCode = "200", description = "Comment list",
            content = @Content(schema = @Schema(implementation = CommentDTO.class)))
    public ResponseEntity<List<CommentDTO>> list(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId) {
        return ResponseEntity.ok(commentService.findByAnalysisId(analysisId));
    }

    @PostMapping
    @Operation(summary = "Add comment", description = "Adds a comment to the analysis as the current user")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comment created",
                    content = @Content(schema = @Schema(implementation = CommentDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid input")
    })
    public ResponseEntity<CommentDTO> create(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @RequestBody CommentInput input) {
        return ResponseEntity.ok(commentService.create(analysisId, input.comment()));
    }

    @PutMapping("/{commentId}")
    @Operation(summary = "Edit comment", description = "Edits a comment (owner or admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Comment updated",
                    content = @Content(schema = @Schema(implementation = CommentDTO.class))),
            @ApiResponse(responseCode = "404", description = "Comment not found")
    })
    public ResponseEntity<CommentDTO> update(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @Parameter(description = "Comment ID", required = true) @PathVariable int commentId,
            @RequestBody CommentInput input) {
        return ResponseEntity.ok(commentService.update(analysisId, commentId, input.comment()));
    }

    @DeleteMapping("/{commentId}")
    @Operation(summary = "Delete comment", description = "Deletes a comment (owner or admin)")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Comment deleted"),
            @ApiResponse(responseCode = "404", description = "Comment not found")
    })
    public ResponseEntity<Void> delete(
            @Parameter(description = "Analysis ID", required = true) @PathVariable int analysisId,
            @Parameter(description = "Comment ID", required = true) @PathVariable int commentId) {
        commentService.delete(analysisId, commentId);
        return ResponseEntity.noContent().build();
    }
}
