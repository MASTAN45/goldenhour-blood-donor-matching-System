package com.lifelink.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.exception.ApiError;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Enforces a strict 100 KB (102,400 bytes) maximum request body limit
 * on both declared Content-Length headers and chunked/streamed payloads.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestBodySizeLimitFilter extends OncePerRequestFilter {

    public static final int MAX_BODY_BYTES = 100 * 1024; // 102,400 bytes (100 KB)

    private ObjectMapper objectMapper = new ObjectMapper();

    @Autowired(required = false)
    public void setObjectMapper(ObjectMapper objectMapper) {
        if (objectMapper != null) {
            this.objectMapper = objectMapper;
        }
    }

    public static class PayloadTooLargeException extends RuntimeException {
        public PayloadTooLargeException(String message) {
            super(message);
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        long declaredLength = request.getContentLengthLong();
        if (declaredLength > MAX_BODY_BYTES) {
            writePayloadTooLarge(response);
            return;
        }

        BoundedRequestWrapper wrapped = new BoundedRequestWrapper(request, MAX_BODY_BYTES);
        try {
            filterChain.doFilter(wrapped, response);
        } catch (PayloadTooLargeException ex) {
            if (!response.isCommitted()) {
                writePayloadTooLarge(response);
            }
        } catch (ServletException ex) {
            if (containsPayloadTooLarge(ex) && !response.isCommitted()) {
                writePayloadTooLarge(response);
                return;
            }
            throw ex;
        }
    }

    public static boolean containsPayloadTooLarge(Throwable ex) {
        Throwable cur = ex;
        while (cur != null) {
            if (cur instanceof PayloadTooLargeException) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    private void writePayloadTooLarge(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiError error = new ApiError(
                Instant.now(),
                HttpStatus.PAYLOAD_TOO_LARGE.value(),
                "PAYLOAD_TOO_LARGE",
                "Request body exceeds maximum allowed size of 100 KB",
                null
        );
        response.getWriter().write(objectMapper.writeValueAsString(error));
    }

    private static final class BoundedRequestWrapper extends HttpServletRequestWrapper {
        private final int maxBytes;
        private final AtomicLong bytesRead = new AtomicLong(0);

        BoundedRequestWrapper(HttpServletRequest request, int maxBytes) {
            super(request);
            this.maxBytes = maxBytes;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            ServletInputStream delegate = super.getInputStream();
            return new ServletInputStream() {
                @Override
                public boolean isFinished() {
                    return delegate.isFinished();
                }

                @Override
                public boolean isReady() {
                    return delegate.isReady();
                }

                @Override
                public void setReadListener(ReadListener readListener) {
                    delegate.setReadListener(readListener);
                }

                @Override
                public int read() throws IOException {
                    int b = delegate.read();
                    if (b != -1 && bytesRead.incrementAndGet() > maxBytes) {
                        throw new PayloadTooLargeException("Request body exceeds 100 KB limit");
                    }
                    return b;
                }

                @Override
                public int read(byte[] b, int off, int len) throws IOException {
                    int count = delegate.read(b, off, len);
                    if (count > 0 && bytesRead.addAndGet(count) > maxBytes) {
                        throw new PayloadTooLargeException("Request body exceeds 100 KB limit");
                    }
                    return count;
                }
            };
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String encoding = getCharacterEncoding();
            return new BufferedReader(new InputStreamReader(
                    getInputStream(),
                    encoding != null ? encoding : StandardCharsets.UTF_8.name()));
        }
    }
}
