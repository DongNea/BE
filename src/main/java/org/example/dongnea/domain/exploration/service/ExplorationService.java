package org.example.dongnea.domain.exploration.service;

import lombok.RequiredArgsConstructor;
import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.common.response.ErrorCode;
import org.example.dongnea.domain.exploration.dto.response.ExplorationMapResponse;
import org.example.dongnea.domain.exploration.dto.response.ExplorationMapResponse.VisitedStore;
import org.example.dongnea.domain.exploration.dto.response.ExplorationRouteResponse;
import org.example.dongnea.domain.exploration.dto.response.ExplorationRouteResponse.Visit;
import org.example.dongnea.domain.receipt.entity.Receipt;
import org.example.dongnea.domain.receipt.repository.ReceiptRepository;
import org.example.dongnea.domain.user.entity.User;
import org.example.dongnea.domain.user.exception.AuthErrorCode;
import org.example.dongnea.domain.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ExplorationService {

    private final ReceiptRepository receiptRepository;
    private final UserRepository userRepository;
    private final ExplorationSettingService settingService;
    private final CityService cityService;
    private final Clock clock;

    // from, to를 생략하면 한 달 전부터 오늘까지. 예) 오늘이 12.23이면 11.23 ~ 12.23
    public ExplorationMapResponse getMap(Long userId, LocalDate from, LocalDate to, Long cityId) {
        Predicate<String> inCity = cityService.addressFilter(cityId);
        Period period = period(from, to);
        List<VisitedStore> stores = findReceipts(userId, period).stream()
                .filter(receipt -> inCity.test(receipt.getStore().getAddress()))
                .collect(Collectors.groupingBy(receipt -> receipt.getStore().getId()))
                .values().stream()
                .map(ExplorationService::toVisitedStore)
                .sorted(Comparator.comparingInt(VisitedStore::visitCount).reversed()
                        .thenComparing(VisitedStore::storeId))
                .toList();
        return new ExplorationMapResponse(period.start(), period.end(), stores, StoreLineConnector.connect(stores),
                settingService.get(userId));
    }

    // 영상에서 프로필 이미지가 움직일 순서. cityId가 없으면 전체 지역
    public ExplorationRouteResponse getRoute(Long userId, LocalDate from, LocalDate to, Long cityId) {
        Predicate<String> inCity = cityService.addressFilter(cityId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(AuthErrorCode.USER_NOT_FOUND));
        Period period = period(from, to);
        List<Visit> visits = findReceipts(userId, period).stream()
                .filter(receipt -> inCity.test(receipt.getStore().getAddress()))
                .sorted(Comparator.comparing(Receipt::getPurchasedAt).thenComparing(Receipt::getId))
                .map(Visit::from)
                .toList();
        return new ExplorationRouteResponse(period.start(), period.end(), user.getProfileImageUrl(), visits);
    }

    private record Period(LocalDate start, LocalDate end) {
    }

    private Period period(LocalDate from, LocalDate to) {
        LocalDate end = to == null ? LocalDate.now(clock) : to;
        LocalDate start = from == null ? end.minusMonths(1) : from;
        if (start.isAfter(end)) {
            throw new CustomException(ErrorCode.BAD_REQUEST, "시작일은 종료일보다 늦을 수 없습니다.");
        }
        return new Period(start, end);
    }

    private List<Receipt> findReceipts(Long userId, Period period) {
        return receiptRepository.findAllWithStore(
                userId, period.start().atStartOfDay(), period.end().plusDays(1).atStartOfDay());
    }

    private static VisitedStore toVisitedStore(List<Receipt> receipts) {
        LocalDate lastVisitedDate = receipts.stream()
                .map(receipt -> receipt.getPurchasedAt().toLocalDate())
                .max(Comparator.naturalOrder()).orElseThrow();
        return VisitedStore.of(receipts.get(0).getStore(), receipts.size(), lastVisitedDate);
    }
}
