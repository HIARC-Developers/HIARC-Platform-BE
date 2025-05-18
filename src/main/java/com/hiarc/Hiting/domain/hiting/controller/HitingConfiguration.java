package com.hiarc.Hiting.domain.hiting.controller;

import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.ResponseEntity;

public interface HitingConfiguration {

    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "200",
                description = "요청 성공",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "COMMON200",
                    "message": "요청 성공",
                    "data": {},
                    "success": true
                }
                """)
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "502",
                description = "오픈 API 정보 불러오기 실패",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "OPENAPI5001",
                    "message": "오픈 API 정보 불러오기 실패",
                    "data": {},
                    "success": false
                }
                """)
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "학회원이 존재하지 않습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "MEMBER4001",
                    "message": "학회원이 존재하지 않습니다.",
                    "data": {},
                    "success": false
                }
                """)
                                }))
    })
    ResponseEntity<ApiResponse<Void>> calculateHitingAndStreak();
}
