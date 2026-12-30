package org.example.dongnea.domain.Store.entity;

import jakarta.persistence.*;
import lombok.*;
import org.example.dongnea.common.entity.BaseEntity;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "review")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
@Builder(access = AccessLevel.PRIVATE)
public class Review extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "review_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", nullable = false)
    private Receipt receipt;

    // 후기 키워드 목록
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "keywords", nullable = false)
    private List<String> keywords;

    public static Review create(Receipt receipt, List<String> keywords) {
        return Review.builder()
                .receipt(receipt)
                .keywords(keywords)
                .build();
    }
}