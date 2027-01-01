package org.example.dongnea.domain.user.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

// 회원과 회원의 모든 데이터를 DB에서 삭제
@Service
@RequiredArgsConstructor
public class UserWithdrawService {

    // 외래키 때문에 참조하는 쪽부터 삭제. user를 참조하는 테이블을 새로 만들면 여기에도 추가해야 함
    private static final List<String> DELETE_QUERIES = List.of(
            "delete from broadcasts where user_item_id in (select id from user_items where user_id = :userId)",
            "delete from room_items where room_id in (select id from rooms where user_id = :userId)",
            "delete from room_presets where room_id in (select id from rooms where user_id = :userId)",
            "delete from rooms where user_id = :userId",
            "delete from user_items where user_id = :userId",
            "delete from ticket_transactions where user_id = :userId",
            "delete from item_generation_requests where user_id = :userId",
            "delete from gacha_records where user_id = :userId",
            "delete from daily_quest where user_id = :userId",
            "delete from review where receipt_id in (select receipt_id from receipt where user_id = :userId)",
            "delete from receipt where user_id = :userId",
            // 직접 만든 아이템은 다른 사용자가 뽑은 적이 있으면 제작자 정보만 지우고 남김
            "delete from items where creator_id = :userId "
                    + "and not exists (select 1 from user_items u where u.item_id = items.id) "
                    + "and not exists (select 1 from gacha_records g where g.item_id = items.id)",
            "update items set creator_id = null where creator_id = :userId",
            "delete from exploration_settings where user_id = :userId",
            "delete from refresh_token where user_id = :userId",
            "delete from user where user_id = :userId"
    );

    private final UserRepository userRepository;
    private final EntityManager em;

    // S3에서 지워야 할 이미지 URL을 반환
    @Transactional
    public List<String> withdraw(Long userId) {
        // 영수증 인증이나 뽑기가 동시에 데이터를 추가하지 못하도록 먼저 잠금
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));

        List<String> imageUrls = new ArrayList<>(em.createQuery(
                        "select r.imageUrl from Receipt r where r.user.id = :userId", String.class)
                .setParameter("userId", userId).getResultList());
        if (user.getProfileImageUrl() != null) {
            imageUrls.add(user.getProfileImageUrl());
        }
        imageUrls.addAll(em.createNativeQuery("""
                select preview_image_url from item_generation_requests r
                where r.user_id = :uid and preview_image_url is not null
                and not exists (select 1 from user_items u where u.item_id = r.item_id and u.user_id <> :uid)
                and not exists (select 1 from gacha_records g where g.item_id = r.item_id and g.user_id <> :uid)
                """, String.class).setParameter("uid", userId).getResultList());

        DELETE_QUERIES.forEach(sql -> em.createNativeQuery(sql).setParameter("userId", userId).executeUpdate());
        em.clear();
        return imageUrls;
    }
}
