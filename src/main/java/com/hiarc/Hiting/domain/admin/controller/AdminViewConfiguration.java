package com.hiarc.Hiting.domain.admin.controller;

import com.hiarc.Hiting.domain.admin.dto.DateViewDTO;
import com.hiarc.Hiting.domain.admin.dto.LevelSolvedDTO;
import com.hiarc.Hiting.domain.admin.dto.WrapRecentEventDTO;
import com.hiarc.Hiting.domain.admin.dto.WrapRecentSeasonDTO;
import com.hiarc.Hiting.domain.hiting.dto.HitingDTO;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "AdminView", description = "관리자 페이지 Get 관련 API ")
public interface AdminViewConfiguration {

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
                                        "seasonStart": "2025-04-01T01:15:17.103Z",
                                        "seasonEnd": "2025-04-01T01:15:17.104Z",
                                        "div1List": [
                                          {
                                            "name": "string",
                                            "handle": "string",
                                            "tier_level": 0,
                                            "totalHiting": 0,
                                            "seasonHiting": 0,
                                            "streakStart": "2025-04-01",
                                            "streakEnd": "2025-04-01"
                                          }
                                        ],
                                        "div2List": [
                                          {
                                            "name": "string",
                                            "handle": "string",
                                            "tier_level": 0,
                                            "totalHiting": 0,
                                            "seasonHiting": 0,
                                            "streakStart": "2025-04-01",
                                            "streakEnd": "2025-04-01"
                                          }
                                        ],
                                        "div3List": [
                                          {
                                            "name": "string",
                                            "handle": "string",
                                            "tier_level": 0,
                                            "totalHiting": 0,
                                            "seasonHiting": 0,
                                            "streakStart": "2025-04-01",
                                            "streakEnd": "2025-04-01"
                                          }
                                        ]
                                      },
                                      "success": true
                                    }
                """)
                                }))
    })
    @Operation(summary = "지난 시즌 기록 확인 API")
    ResponseEntity<ApiResponse<WrapRecentSeasonDTO>> checkRecentSeason();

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
                        "eventCategory": "DOUBLE_EVENT",
                        "detailCategory": "false",
                        "eventStart": "2025-04-01T01:22:34.972Z",
                        "eventEnd": "2025-04-01T01:22:34.972Z",
                        "eventList": [
                            {
                                "name": "string",
                                "handle": "string",
                                "eventHiting": 0
                            }
                        ]},
                    "success": true
                }
                """)
                                }))
    })
    @Operation(summary = "지난 이벤트 기록 확인 API")
    ResponseEntity<ApiResponse<WrapRecentEventDTO>> checkRecentEvent();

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
                                             "season": {
                                                 "start": "1970-01-01T00:00:00",
                                                 "end": "1970-01-01T00:00:00"
                                             },
                                             "event": {
                                                 "start": "2025-03-08T16:35:03.884",
                                                 "end": "2025-03-09T11:35:03.884",
                                                 "eventCategory": "DOUBLE_EVENT",
                                                 "detailCategory": "false"
                                             }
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
    @Operation(summary = "현재 시즌 및 이벤트 확인 API")
    ResponseEntity<ApiResponse<DateViewDTO>> checkDate();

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
                    "data": [
                        {
                            "level": 0,
                            "each_solved": 0
                        },
                        {
                            "level": 1,
                            "each_solved": 22
                        }
                    ],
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
                                }))
    })
    @Operation(summary = "현재 level별 solved값 확인")
    ResponseEntity<ApiResponse<List<LevelSolvedDTO>>> checkLevelSolved(@RequestParam String handle);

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
                        "totalHiting" : 3,
                        "seasonHiting" : 4,
                        "dailyHiting" : 1,
                        "eventHiting" : 3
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
                    "data" : {},
                    "success": false
                }
                """)
                                }))
    })
    @Operation(summary = "현재 하이팅값 확인")
    ResponseEntity<ApiResponse<HitingDTO>> checkEachHiting(@RequestParam String handle);
}
