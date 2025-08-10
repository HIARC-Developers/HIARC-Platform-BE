package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.dto.MemberDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.opencsv.CSVWriter;
import com.opencsv.bean.StatefulBeanToCsv;
import com.opencsv.bean.StatefulBeanToCsvBuilder;
import com.opencsv.exceptions.CsvDataTypeMismatchException;
import com.opencsv.exceptions.CsvRequiredFieldEmptyException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberExcelService {

    private final MemberService memberService;

    @Transactional(readOnly = true)
    public void downloadMembersBySemester(Long semesterId, HttpServletResponse response) throws IOException {
        List<MemberDto> memberList = memberService.findMembersBySemester(semesterId);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"members_" + semesterId + ".csv\"");

        try (Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8)) {
            writer.write("\uFEFF"); // BOM for UTF-8

            StatefulBeanToCsv<MemberDto> beanToCsv = new StatefulBeanToCsvBuilder<MemberDto>(writer)
                    .withQuotechar(CSVWriter.NO_QUOTE_CHARACTER)
                    .build();

            beanToCsv.write(memberList);
        } catch (CsvDataTypeMismatchException | CsvRequiredFieldEmptyException e) {
            throw new GeneralException(ErrorStatus.CSV_WRITE_ERROR);
        }
    }
}
