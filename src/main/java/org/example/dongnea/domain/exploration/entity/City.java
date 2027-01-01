package org.example.dongnea.domain.exploration.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

// 영상에서 고를 수 있는 시/군. 서버를 시작할 때 CitySeeder가 저장
@Entity
@Table(name = "city")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class City {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "city_id")
    private Long id;

    // 화면에 표시할 이름. 예) 서울, 수원시
    @Column(name = "name", nullable = false, length = 30)
    private String name;

    // 매장 주소의 앞부분. 예) 서울, 경기 수원시
    @Column(name = "address_prefix", nullable = false, unique = true, length = 50)
    private String addressPrefix;

    public static City create(String name, String addressPrefix) {
        City city = new City();
        city.name = name;
        city.addressPrefix = addressPrefix;
        return city;
    }
}
