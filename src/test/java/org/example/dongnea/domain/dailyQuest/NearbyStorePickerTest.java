package org.example.dongnea.domain.dailyQuest;

import org.example.dongnea.domain.store.client.KakaoCategory;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.dailyQuest.service.NearbyStorePicker;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class NearbyStorePickerTest {

    private final KakaoPlaceClient client = mock(KakaoPlaceClient.class);
    private final NearbyStorePicker picker = new NearbyStorePicker(client);

    @Test
    void 최대_검색_반경_밖은_제외하고_중복_매장은_한번만_선정한다() {
        given(client.findNearby(any(), anyDouble(), anyDouble(), anyInt()))
                .willReturn(List.of(place("near", "37.59"), place("far", "37.80")));
        assertThat(picker.pick(37.58, 127.0, 5)).extracting(KakaoPlace::id).containsExactly("near");
    }

    @Test
    void 가까운_매장을_유지하며_다섯곳을_채우면_검색을_멈춘다() {
        Set<Integer> radii = new HashSet<>();
        given(client.findNearby(any(), anyDouble(), anyDouble(), anyInt())).willAnswer(call -> {
            int radius = call.getArgument(3);
            radii.add(radius);
            if (radius <= 1500) return List.of(place("a","37.59"), place("b","37.59"), place("c","37.59"),
                    place("outside","37.61"));
            if (radius == 2000) return List.of(place("a","37.59"), place("d","37.596"));
            return List.of(place("e","37.60"), place("f","37.60"));
        });
        assertThat(picker.pick(37.58, 127.0, 5)).extracting(KakaoPlace::id)
                .hasSize(5).doesNotHaveDuplicates().contains("a","b","c","d").doesNotContain("outside");
        assertThat(radii).containsExactlyInAnyOrder(500, 1500, 2000, 3000);
    }

    @Test
    void 모든_카테고리에서_고른다() {
        given(client.findNearby(any(), anyDouble(), anyDouble(), anyInt())).willAnswer(call -> {
            KakaoCategory category = call.getArgument(0);
            return List.of(place(category.name(), "37.58"));
        });
        assertThat(picker.pick(37.58, 127.0, 5)).extracting(KakaoPlace::id)
                .containsExactlyInAnyOrder("RESTAURANT", "CAFE", "CULTURE", "ATTRACTION", "MART");
    }

    @Test
    void 매번_다르게_고른다() {
        given(client.findNearby(any(), anyDouble(), anyDouble(), anyInt()))
                .willReturn(IntStream.range(0, 15).mapToObj(i -> place("p" + i, "37.58")).toList());
        Set<Set<String>> picks = new HashSet<>();
        for (int i = 0; i < 20; i++) {
            List<String> ids = picker.pick(37.58, 127.0, 5).stream().map(KakaoPlace::id).toList();
            assertThat(ids).hasSize(5).doesNotHaveDuplicates();
            picks.add(Set.copyOf(ids));
        }
        assertThat(picks).hasSizeGreaterThan(1);
    }

    @Test
    void 카카오_카테고리_검색_결과를_변환한다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://dapi.kakao.com/v2/local/search/category.json"
                        + "?category_group_code=CE7&x=127.0&y=37.58&radius=500&sort=distance"))
                .andRespond(withSuccess("""
                        {"documents":[{"id":"9","place_name":"카페","category_group_code":"CE7",
                         "road_address_name":"서울 도로명","address_name":"서울 지번","x":"127.001","y":"37.581"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(new KakaoPlaceClient(builder, "key").findNearby(KakaoCategory.CAFE, 37.58, 127.0, 500))
                .containsExactly(new KakaoPlace("9", "카페", StoreCategory.CAFE, "서울 도로명",
                        new BigDecimal("37.5810000"), new BigDecimal("127.0010000")));
    }

    @Test
    void 마트는_카테고리_없이_변환한다() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://dapi.kakao.com/v2/local/search/category.json"
                        + "?category_group_code=MT1&x=127.0&y=37.58&radius=500&sort=distance"))
                .andRespond(withSuccess("""
                        {"documents":[{"id":"7","place_name":"마트","category_group_code":"MT1",
                         "road_address_name":"서울","address_name":"서울","x":"127.001","y":"37.581"}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(new KakaoPlaceClient(builder, "key").findNearby(KakaoCategory.MART, 37.58, 127.0, 500))
                .singleElement().extracting(KakaoPlace::category).isNull();
    }

    private static KakaoPlace place(String id, String latitude) {
        return new KakaoPlace(id, id, StoreCategory.CAFE, "서울", new BigDecimal(latitude), new BigDecimal("127.0"));
    }
}
