package org.example.dongnea.domain.receipt.entity;

import jakarta.persistence.*;
import lombok.*;
import org.example.dongnea.common.entity.BaseEntity;
import org.example.dongnea.domain.Store.entity.Store;
import org.example.dongnea.domain.user.entity.User;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "receipt",
        // 같은 영수증 중복 저장 방지
        uniqueConstraints = @UniqueConstraint(
                name = "uk_receipt_business_purchased_amount",
                columnNames = {"business_number", "purchased_at", "amount"}
        )
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class Receipt extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "receipt_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "store_id", nullable = false)
    private Store store;

    @Column(name = "image_url", nullable = false, length = 2048)
    private String imageUrl;

    // 결제 금액
    @Column(name = "amount", nullable = false)
    private int amount;

    // 결제 일시
    @Column(name = "purchased_at", nullable = false)
    private LocalDateTime purchasedAt;

    // 사업자등록번호 (하이픈 제외 10자리)
    @Column(name = "business_number", length = 10)
    private String businessNumber;

    // 결제 승인 번호
    @Column(name = "approval_number", length = 50)
    private String approvalNumber;

    // 영수증 거래번호
    @Column(name = "transaction_number", length = 100)
    private String transactionNumber;

    public static Receipt create(User user, Store store, String imageUrl, int amount,
                                 LocalDateTime purchasedAt, String businessNumber,
                                 String approvalNumber, String transactionNumber) {
        return Receipt.builder()
                .user(user)
                .store(store)
                .imageUrl(imageUrl)
                .amount(amount)
                .purchasedAt(purchasedAt)
                .businessNumber(businessNumber)
                .approvalNumber(approvalNumber)
                .transactionNumber(transactionNumber)
                .build();
    }
}

