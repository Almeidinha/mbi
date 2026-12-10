package com.msoft.mbi.model;

import lombok.Getter;
import lombok.Setter;

import jakarta.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "bi_user_documents", schema = "biserver", catalog = "biserver")
@IdClass(BIUserDocumentsPK.class)
public class BIUserDocumentsEntity {

    @Id
    @Column(name = "document_id", nullable = false)
    private int documentId;

    @Id
    @Column(name = "user_id", nullable = false)
    private int userId;

    @Basic
    @Column(name = "allow_modification", nullable = false)
    private boolean allowModification;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "document_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIDocumentsEntity biDocumentByDocument;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", referencedColumnName = "id", nullable = false, insertable = false, updatable = false)
    private BIUserEntity biUserByUser;

}
