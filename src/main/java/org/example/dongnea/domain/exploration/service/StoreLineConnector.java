package org.example.dongnea.domain.exploration.service;

import org.example.dongnea.domain.exploration.dto.response.ExplorationMapResponse.Line;
import org.example.dongnea.domain.exploration.dto.response.ExplorationMapResponse.VisitedStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 가까운 매장끼리 선으로 잇는다.
 * 각자 가장 가까운 매장만 이으면 지도에서 선이 여러 덩어리로 끊길 수 있어,
 * 모든 매장이 하나로 이어지면서 선의 총 길이가 가장 짧은 방법(최소 신장 트리)을 사용한다.
 */
final class StoreLineConnector {

    private StoreLineConnector() {
    }

    static List<Line> connect(List<VisitedStore> stores) {
        int size = stores.size();
        List<Line> lines = new ArrayList<>();
        if (size < 2) {
            return lines;
        }

        boolean[] connected = new boolean[size];
        int[] nearest = new int[size];          // 이미 이어진 매장 중 가장 가까운 곳
        double[] distance = new double[size];
        Arrays.fill(distance, Double.MAX_VALUE);

        int current = 0;
        connected[current] = true;
        for (int count = 1; count < size; count++) {
            int next = -1;
            for (int i = 0; i < size; i++) {
                if (connected[i]) {
                    continue;
                }
                double candidate = squaredDistance(stores.get(current), stores.get(i));
                if (candidate < distance[i]) {
                    distance[i] = candidate;
                    nearest[i] = current;
                }
                if (next == -1 || distance[i] < distance[next]) {
                    next = i;
                }
            }
            connected[next] = true;
            lines.add(new Line(stores.get(nearest[next]).storeId(), stores.get(next).storeId()));
            current = next;
        }
        return lines;
    }

    // 거리 비교용. 경도 1도는 위도 1도보다 짧으므로 보정
    private static double squaredDistance(VisitedStore a, VisitedStore b) {
        double latitude = a.latitude().doubleValue() - b.latitude().doubleValue();
        double middle = Math.toRadians((a.latitude().doubleValue() + b.latitude().doubleValue()) / 2);
        double longitude = (a.longitude().doubleValue() - b.longitude().doubleValue()) * Math.cos(middle);
        return latitude * latitude + longitude * longitude;
    }
}
