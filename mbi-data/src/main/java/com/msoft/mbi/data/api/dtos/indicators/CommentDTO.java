package com.msoft.mbi.data.api.dtos.indicators;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class CommentDTO {

    private Integer id;
    private int indicatorId;
    private int userId;
    private String userName;
    private String comment;
    private Date createdAt;
    private Date updatedAt;
}
