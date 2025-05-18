package com.hiarc.Hiting.domain.admin.controller;

import com.hiarc.Hiting.domain.admin.dto.*;
import com.hiarc.Hiting.domain.hiting.dto.HitingDTO;
import com.hiarc.Hiting.global.common.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Admin", description = "관리자 페이지 관련 API ")
public interface AdminConfiguration {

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
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "입력 중 일부 handle이 중복되었습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "MEMBER4006",
                    "message": "입력 중 일부 handle이 중복되었습니다.",
                    "data": [
                       "kckc0608"
                    ],
                    "success": false
                }
                """)
                                }))
    })
    @Operation(
            summary = "새로운 학기 시작 및 학생 리스트 추가 API",
            description = "새로운 학기가 시작될때 학회원 정보 등록. DB 삭제 후 다시 생성. solvedAC에서 티어 받아오고 div계산까지 진행됨.")
    ResponseEntity<ApiResponse<?>> resetTermAndAddStudents(@RequestBody List<StudentRequestDTO> requests);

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
    @Operation(summary = "시즌 DB 초기화 API", description = "시즌이 끝났을때 실행. 어드민 페이지 중 지난시즌 목록 수정, seasonHiting값 0으로 초기화")
    ResponseEntity<ApiResponse<Void>> resetSeason();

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
    @Operation(summary = "이벤트 관련 DB 초기화 API", description = "이벤트가 끝났을때 실행. 어드민 페이지 중 지난이벤트 목록 수정, eventHiting값 0으로 초기화")
    ResponseEntity<ApiResponse<Void>> resetEvent();

    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "201",
                description = "생성 완료",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "COMMON201",
                    "message": "생성 완료",
                    "data": {},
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
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "날짜 형식이 올바르지 않습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "DATE4001",
                    "message": "날짜 형식이 올바르지 않습니다.",
                    "data": {},
                    "success": false
                }
                """)
                                }))
    })
    @Operation(summary = "새로운 시즌 기간 등록 API", description = "시즌 기간 등록")
    ResponseEntity<ApiResponse<Void>> changeSeasonDate(@RequestBody DateDTO request);

    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "201",
                description = "생성 완료",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "COMMON201",
                    "message": "생성 완료",
                    "data": {},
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
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "날짜 형식이 올바르지 않습니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "DATE4001",
                    "message": "날짜 형식이 올바르지 않습니다.",
                    "data": {},
                    "success": false
                }
                """)
                                }))
    })
    @Operation(summary = "새로운 이벤트 기간 등록 API", description = "이벤트 기간 및 유형, 상세정보 등록, eventHiting 초기화")
    ResponseEntity<ApiResponse<Void>> changeEventDate(@RequestBody EventDTO request);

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
    @Operation(summary = "시즌 중도 중단 API", description = "시즌 끝나는 날짜를 변경함으로 중단한다. 현재 날짜보다 미래 시간을 입력할 것.")
    ResponseEntity<ApiResponse<Void>> changeSeasonEndOnly(@RequestBody LocalDateTime end);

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
    @Operation(summary = "이벤트 중도 중단 API", description = "이벤트 끝나는 날짜를 변경함으로 중단한다. 현재 날짜보다 미래 시간을 입력할 것.")
    ResponseEntity<ApiResponse<Void>> changeEventEndOnly(@RequestBody LocalDateTime end);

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
    @Operation(summary = "최초 시즌 기간 등록 API", description = "DB 삭제시 최초 1회 필요함")
    ResponseEntity<ApiResponse<Void>> changeFirstSeasonDate();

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
                responseCode = "500",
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
                                })),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "409",
                description = "이미 존재하는 학회원입니다.",
                content =
                        @Content(
                                mediaType = "application/json",
                                examples = {
                                    @ExampleObject(
                                            value =
                                                    """
                {
                    "code": "MEMBER4002",
                    "message": "이미 존재하는 학회원입니다.",
                    "data": [
                         "optiprime"
                    ],
                    "success": false
                }
                """)
                                }))
    })
    @Operation(summary = "학회원 1명 등록 API", description = "학회원 정보 등록 + solvedAc에서 티어 가져옴 + div 부여")
    ResponseEntity<ApiResponse<?>> addOneStudent(@RequestBody StudentRequestDTO request);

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
    @Operation(summary = "하이팅값 직접 수정 API", description = "현재 하이팅값에서 더하고싶은 값을 입력")
    ResponseEntity<ApiResponse<Void>> changeHiting(@RequestParam String handle, @RequestBody HitingDTO request);
}
