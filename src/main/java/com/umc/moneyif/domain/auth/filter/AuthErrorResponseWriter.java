package com.umc.moneyif.domain.auth.filter;

import com.umc.moneyif.global.response.ErrorResponse;
import com.umc.moneyif.global.response.code.BaseResponseCode;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 필터 단계에서 거절할 때 쓰는 응답 작성기.
 *
 * <p>필터는 디스패처서블릿 앞이라 GlobalExceptionHandler(@RestControllerAdvice)가
 * 잡지 못한다. 그냥 두면 Spring 기본 HTML 오류 페이지가 나가서 프론트가 받는
 * 응답 모양이 API마다 달라지므로, 여기서 같은 ErrorResponse를 직접 써준다.
 */
@Component
@RequiredArgsConstructor
public class AuthErrorResponseWriter {

    private final ObjectMapper objectMapper;

    public void write(HttpServletResponse response, BaseResponseCode code) throws IOException {
        response.setStatus(code.getHttpStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ErrorResponse.from(code));
    }
}
