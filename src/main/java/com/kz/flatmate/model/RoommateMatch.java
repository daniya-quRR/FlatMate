package com.kz.flatmate.model;

import jakarta.persistence.*;

@Entity
@Table(name = "roommate_matches_v2", uniqueConstraints =
        @UniqueConstraint(columnNames = {"user_one_id", "user_two_id"}))
public class RoommateMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_one_id", nullable = false)
    private Long userOneId;

    @Column(name = "user_two_id", nullable = false)
    private Long userTwoId;

    private boolean userOneConfirmed;
    private boolean userTwoConfirmed;

    private boolean userOnePaymentSubmitted;
    private boolean userTwoPaymentSubmitted;
    private boolean userOnePaymentApproved;
    private boolean userTwoPaymentApproved;
    private java.time.LocalDateTime userOnePaymentApprovedAt;
    private java.time.LocalDateTime userTwoPaymentApprovedAt;
    @Column(columnDefinition = "TEXT")
    private String userOnePaymentProof;
    @Column(columnDefinition = "TEXT")
    private String userTwoPaymentProof;
    @Column(length = 100)
    private String userOnePaymentReference;
    @Column(length = 100)
    private String userTwoPaymentReference;

    private boolean userOneLivesTogetherConfirmed;
    private boolean userTwoLivesTogetherConfirmed;
    private boolean userOnePhotoConsent;
    private boolean userTwoPhotoConsent;
    @Column(columnDefinition = "TEXT")
    private String cohabitationProofPhoto;
    private boolean cohabitationVerified;
    private java.time.LocalDateTime cohabitationVerifiedAt;

    public Long getId() { return id; }
    public Long getUserOneId() { return userOneId; }
    public void setUserOneId(Long userOneId) { this.userOneId = userOneId; }
    public Long getUserTwoId() { return userTwoId; }
    public void setUserTwoId(Long userTwoId) { this.userTwoId = userTwoId; }
    public boolean isUserOneConfirmed() { return userOneConfirmed; }
    public void setUserOneConfirmed(boolean userOneConfirmed) { this.userOneConfirmed = userOneConfirmed; }
    public boolean isUserTwoConfirmed() { return userTwoConfirmed; }
    public void setUserTwoConfirmed(boolean userTwoConfirmed) { this.userTwoConfirmed = userTwoConfirmed; }
    public boolean isConfirmed() { return userOneConfirmed && userTwoConfirmed; }
    public boolean isUserOnePaymentSubmitted() { return userOnePaymentSubmitted; }
    public void setUserOnePaymentSubmitted(boolean value) { userOnePaymentSubmitted = value; }
    public boolean isUserTwoPaymentSubmitted() { return userTwoPaymentSubmitted; }
    public void setUserTwoPaymentSubmitted(boolean value) { userTwoPaymentSubmitted = value; }
    public boolean isUserOnePaymentApproved() { return userOnePaymentApproved; }
    public void setUserOnePaymentApproved(boolean value) { userOnePaymentApproved = value; }
    public boolean isUserTwoPaymentApproved() { return userTwoPaymentApproved; }
    public void setUserTwoPaymentApproved(boolean value) { userTwoPaymentApproved = value; }
    public java.time.LocalDateTime getUserOnePaymentApprovedAt() { return userOnePaymentApprovedAt; }
    public void setUserOnePaymentApprovedAt(java.time.LocalDateTime value) { userOnePaymentApprovedAt = value; }
    public java.time.LocalDateTime getUserTwoPaymentApprovedAt() { return userTwoPaymentApprovedAt; }
    public void setUserTwoPaymentApprovedAt(java.time.LocalDateTime value) { userTwoPaymentApprovedAt = value; }
    public String getUserOnePaymentProof() { return userOnePaymentProof; }
    public void setUserOnePaymentProof(String value) { userOnePaymentProof = value; }
    public String getUserTwoPaymentProof() { return userTwoPaymentProof; }
    public void setUserTwoPaymentProof(String value) { userTwoPaymentProof = value; }
    public String getUserOnePaymentReference() { return userOnePaymentReference; }
    public void setUserOnePaymentReference(String value) { userOnePaymentReference = value; }
    public String getUserTwoPaymentReference() { return userTwoPaymentReference; }
    public void setUserTwoPaymentReference(String value) { userTwoPaymentReference = value; }
    public boolean isUserOneLivesTogetherConfirmed() { return userOneLivesTogetherConfirmed; }
    public void setUserOneLivesTogetherConfirmed(boolean value) { userOneLivesTogetherConfirmed = value; }
    public boolean isUserTwoLivesTogetherConfirmed() { return userTwoLivesTogetherConfirmed; }
    public void setUserTwoLivesTogetherConfirmed(boolean value) { userTwoLivesTogetherConfirmed = value; }
    public boolean isUserOnePhotoConsent() { return userOnePhotoConsent; }
    public void setUserOnePhotoConsent(boolean value) { userOnePhotoConsent = value; }
    public boolean isUserTwoPhotoConsent() { return userTwoPhotoConsent; }
    public void setUserTwoPhotoConsent(boolean value) { userTwoPhotoConsent = value; }
    public String getCohabitationProofPhoto() { return cohabitationProofPhoto; }
    public void setCohabitationProofPhoto(String value) { cohabitationProofPhoto = value; }
    public boolean isCohabitationVerified() { return cohabitationVerified; }
    public void setCohabitationVerified(boolean value) { cohabitationVerified = value; }
    public java.time.LocalDateTime getCohabitationVerifiedAt() { return cohabitationVerifiedAt; }
    public void setCohabitationVerifiedAt(java.time.LocalDateTime value) { cohabitationVerifiedAt = value; }

    public boolean hasBothPaymentsApproved() { return userOnePaymentApproved && userTwoPaymentApproved; }
    public boolean isCohabitationSubmitted() {
        return userOneLivesTogetherConfirmed && userTwoLivesTogetherConfirmed
                && userOnePhotoConsent && userTwoPhotoConsent
                && cohabitationProofPhoto != null && !cohabitationProofPhoto.isBlank();
    }
}
