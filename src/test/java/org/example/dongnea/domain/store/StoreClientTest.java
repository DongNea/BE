package org.example.dongnea.domain.store;

import org.example.dongnea.common.exception.CustomException;
import org.example.dongnea.domain.store.client.BusinessStatus;
import org.example.dongnea.domain.store.client.BusinessStatusClient;
import org.example.dongnea.domain.store.client.KakaoPlace;
import org.example.dongnea.domain.store.client.KakaoPlaceClient;
import org.example.dongnea.domain.store.enums.StoreCategory;
import org.example.dongnea.domain.store.exception.StoreErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class StoreClientTest {

    private static final String ADDRESS = """
            {"documents":[{"address_name":"서울 종로구 대학로 130","x":"127.001","y":"37.582"}]}""";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

    @Test
    void 이름이_맞는_매장을_찾는다() {
        KakaoPlaceClient client = new KakaoPlaceClient(builder, "key");
        respondAddress(ADDRESS);
        respondKeyword("""
                {"documents":[
                 {"id":"1","place_name":"다른가게","category_group_code":"FD6","road_address_name":"a","address_name":"b","x":"127.0","y":"37.5"},
                 {"id":"2","place_name":"동네 카페 혜화점","category_group_code":"CE7","road_address_name":"","address_name":"서울 종로구 동숭동 1","x":"127.00212345678","y":"37.5821"}]}
                """);

        assertThat(client.findStore("서울 종로구 대학로 130", "(주)동네카페")).contains(new KakaoPlace(
                "2", "동네 카페 혜화점", StoreCategory.CAFE, "서울 종로구 동숭동 1",
                new BigDecimal("37.5821000"), new BigDecimal("127.0021235")));
        server.verify();
    }

    @Test
    void 이름이_맞는_매장이_없으면_비어_있다() {
        KakaoPlaceClient client = new KakaoPlaceClient(builder, "key");
        respondAddress(ADDRESS);
        respondKeyword("{\"documents\":[]}");
        assertThat(client.findStore("서울", "동네카페")).isEmpty();
    }

    @Test
    void 카카오_오류는_매장_없음과_구분한다() {
        KakaoPlaceClient client = new KakaoPlaceClient(builder, "key");
        server.expect(requestTo(startsWith("https://dapi.kakao.com"))).andRespond(withServerError());
        assertThatThrownBy(() -> client.findStore("서울", "동네카페"))
                .isInstanceOfSatisfying(CustomException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(StoreErrorCode.STORE_CHECK_FAILED));
    }

    @Test
    void 검색어로_주변_매장을_찾고_매장이_아닌_곳은_제외한다() {
        KakaoPlaceClient client = new KakaoPlaceClient(builder, "key");
        server.expect(requestTo("https://dapi.kakao.com/v2/local/search/keyword.json"
                        + "?query=A%26B&x=127.0&y=37.58&radius=20000&sort=distance"))
                .andRespond(withSuccess("""
                        {"documents":[
                         {"id":"1","place_name":"A&B역","category_group_code":"SW8","road_address_name":"a","address_name":"b","x":"127.0","y":"37.5"},
                         {"id":"2","place_name":"A&B 카페","category_group_code":"CE7","road_address_name":"a","address_name":"b","x":"127.0","y":"37.5"},
                         {"id":"3","place_name":"A&B 옷가게","category_group_code":"","road_address_name":"a","address_name":"b","x":"127.0","y":"37.5"}]}
                        """, MediaType.APPLICATION_JSON));
        assertThat(client.searchStores("A&B", 37.58, 127.0)).extracting(KakaoPlace::id).containsExactly("2", "3");
    }

    @ParameterizedTest
    @CsvSource({"01,ACTIVE", "02,CLOSED", "03,CLOSED", "'',UNREGISTERED"})
    void 사업자_상태를_변환한다(String code, BusinessStatus expected) {
        BusinessStatusClient client = new BusinessStatusClient(builder, "a+b/c==");
        // 인증키의 특수문자가 인코딩되어야 함
        server.expect(requestTo("https://api.odcloud.kr/api/nts-businessman/v1/status?serviceKey=a%2Bb%2Fc%3D%3D"))
                .andExpect(content().json("{\"b_no\":[\"1018126409\"]}"))
                .andRespond(withSuccess("{\"status_code\":\"OK\",\"data\":[{\"b_no\":\"1018126409\",\"b_stt_cd\":\"" + code + "\"}]}",
                        MediaType.APPLICATION_JSON));
        assertThat(client.getStatus("1018126409")).isEqualTo(expected);
    }

    private void respondAddress(String body) {
        server.expect(requestTo(startsWith("https://dapi.kakao.com/v2/local/search/address.json?query=%EC")))
                .andExpect(header("Authorization", "KakaoAK key"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void respondKeyword(String body) {
        server.expect(requestTo(startsWith("https://dapi.kakao.com/v2/local/search/keyword.json?query=")))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }
}
