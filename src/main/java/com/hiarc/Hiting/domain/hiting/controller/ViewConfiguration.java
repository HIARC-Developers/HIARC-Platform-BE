package com.hiarc.Hiting.domain.hiting.controller;

import com.hiarc.Hiting.domain.hiting.dto.view.HandleResponseDTO;
import com.hiarc.Hiting.domain.hiting.dto.view.WrapStreakListDTO;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

public interface ViewConfiguration {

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
                    "data": {
                        "seasonTotal": 0,
                        "streakList": [
                            {
                                "handle": "string",
                                "tier": 0,
                                "div": 0,
                                "seasonStreak": 0,
                                "totalStreak": 0,
                                "startDate": "2025-04-01"
                            }
                        ]
                    },
                    "success": true
                }
                """)
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "DATE entity가 존재하지 않습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "DATE4002",
                    "message": "DATE entity가 존재하지 않습니다.",
                    "data": {},
                    "success": false
                }
                """)
                                }))
    })
    ResponseEntity<ApiResponse<WrapStreakListDTO>> streakListView();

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
                    "data": {
                        "streakRatio": 0,
                        "rankingList": [
                            {
                                "handle": "string",
                                "tier": 0,
                                "dailyHiting" : 0,
                                "totalHiting": 0,
                                "event": false
                            },
                            {
                                "handle": "string",
                                "tier": 0,
                                "dailyHiting" : 0,
                                "totalHiting": 0,
                                "event": false
                            }
                       ]
                    },
                    "success": true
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
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "HITING entity가 존재하지 않습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "MEMBER4004",
                    "message": "HITING entity가 존재하지 않습니다.",
                    "data": {},
                    "success": false
                }
                """)
                                }))
    })
    ResponseEntity<ApiResponse<?>> divListView(@PathVariable("div") int div);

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
                                "data": {
                                    "streakList": [
                                        {
                                            "handle": "string",
                                            "tier": 0,
                                            "div": 0,
                                            "seasonStreak": 0,
                                            "totalStreak": 0,
                                            "startDate": "2025-03-20"
                                        }
                                    ],
                                    "div1List": [
                                        {
                                            "handle": "string",
                                            "totalHiting": 0,
                                            "rank": 0,
                                            "tier": 0
                                        }
                                    ],
                                    "div2List": [
                                        {
                                            "handle": "string",
                                            "totalHiting": 0,
                                            "rank": 0,
                                            "tier": 0
                                        }
                                    ],
                                    "div3List": [
                                        {
                                            "handle": "string",
                                            "totalHiting": 0,
                                            "rank": 0,
                                            "tier": 0
                                        }
                                    ],
                                    "eventList" : [
                                        {
                                            "handle": "string",
                                            "tier" : 0,
                                            "eventHiting" : 0
                                        }
                                    ]
                                },
                                "success": true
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
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "404",
                description = "HITING entity가 존재하지 않습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "MEMBER4004",
                    "message": "HITING entity가 존재하지 않습니다.",
                    "data": {},
                    "success": false
                }
                """)
                                }))
    })
    ResponseEntity<ApiResponse<HandleResponseDTO>> findByHandleView(@RequestParam String handle);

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
                                }))
    })
    ResponseEntity<ApiResponse<?>> mainView();
}
