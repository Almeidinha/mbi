package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_schedule", schema = "biserver", catalog = "biserver")
@IdClass(BIScheduleUserPK.class)
public class BIUserScheduleEntity {

    @Id
    @Column(name = "schedule_id", nullable = false)
    private int scheduleId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "schedule_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIScheduleEntity biScheduleUserBySchedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
