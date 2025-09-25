package com.example.boardservice.client;

import com.example.boardservice.dto.AddActivityScoreRequestDto;
import com.example.boardservice.dto.UserResponseDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Component
public class UserClient {
    private final RestClient restClient;

    public UserClient(@Value("${client.user-service.url}") String userServiceUrl) {
        this.restClient = RestClient.builder()
                .baseUrl(userServiceUrl)
                .build();
    }

    public Optional<UserResponseDto> fetchUser(Long userId) {

        try {
            UserResponseDto userResponseDto = this.restClient.get()
                    .uri("/internal/users/{userId}", userId)
                    .retrieve()
                    .body(UserResponseDto.class);
            return Optional.ofNullable(userResponseDto);
        } catch (RestClientException e) {
            // 로깅 : 예외 발생 시 로그를 남겨 문제를 파악할 수 있게 해야 함
            // log.error("사용자 정보 조회 실패");
            return Optional.empty();
        }
    }

    public List<UserResponseDto> fetchUserByIds(List<Long> ids) {
        try {
            return this.restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/internal/users")
                            .queryParam("ids", ids)
                            .build()
                    )
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientException e) {
            return Collections.emptyList();
        }
    }

    public void addActivityScore(Long userId, int score) {
        AddActivityScoreRequestDto addActivityScoreRequestDto = new AddActivityScoreRequestDto(userId, score);

        this.restClient.post()
                .uri("/internal/users/activity-score/add")
                .contentType(MediaType.APPLICATION_JSON)
                .body(addActivityScoreRequestDto)
                .retrieve()
                .toBodilessEntity();
    }
}
