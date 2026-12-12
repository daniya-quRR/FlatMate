package com.kz.flatmate.repository;

import com.kz.flatmate.model.PaymentReceiptReview;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentReceiptReviewRepository extends JpaRepository<PaymentReceiptReview, Long> {
    List<PaymentReceiptReview> findAllByOrderBySubmittedAtDesc();
    List<PaymentReceiptReview> findByMatchIdAndUserIdOrderBySubmittedAtDesc(Long matchId, Long userId);
}
