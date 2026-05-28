package cn.example.growthagent.dto;

import java.util.List;

public record PageResponse<T>(List<T> items, long total) {
}
