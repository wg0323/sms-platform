package com.company.sms.framework.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdempotencyKeyAspectTest {

    private final IdempotencyKeyService keys = mock(IdempotencyKeyService.class);
    private final IdempotencyProperties properties = new IdempotencyProperties();
    private final ObjectMapper json = new ObjectMapper();
    private final CurrentUserProvider user = () -> "tester";
    private final IdempotencyKeyAspect aspect =
        new IdempotencyKeyAspect(keys, user, properties, json);

    private ProceedingJoinPoint point;

    static class Sample {
        @Idempotent
        public String handle() {
            return "ok";
        }

        @Idempotent
        public void voidHandle() {
        }

        @Idempotent
        public Void boxedHandle() {
            return null;
        }

        @Idempotent(enabled = false)
        public String disabledHandle() {
            return "ok";
        }

        @Idempotent(scope = "custom:scope")
        public String scopedHandle() {
            return "ok";
        }
    }

    @BeforeEach
    void setUp() throws Throwable {
        Method method = Sample.class.getDeclaredMethod("handle");
        point = mock(ProceedingJoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(method);
        when(point.getSignature()).thenReturn(signature);
        when(point.proceed()).thenReturn("ok");
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void missingKeyReturns400WithoutTouchingRedis() throws Throwable {
        bind(requestWithoutBody());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
        verify(keys, never()).acquire(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void bodyWithoutDigestReturns400() {
        MockHttpServletRequest request = requestWithBody("{\"a\":1}");
        request.addHeader("Idempotency-Key", "abcdefgh");
        bind(request);

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void processingReturns409() {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.conflict());
        bind(validRequest());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void uncachedResultReturns409() {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.resultTooLarge());
        bind(validRequest());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void duplicateReturnsCachedValue() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.duplicate("\"cached\""));
        bind(validRequest());

        Object result = aspect.around(point, annotation());

        assertThat(result).isEqualTo("cached");
        verify(point, never()).proceed();
    }

    @Test
    void firstTimeProceedsAndCompletes() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-1"));
        bind(validRequest());

        Object result = aspect.around(point, annotation());

        assertThat(result).isEqualTo("ok");
        verify(point).proceed();
        verify(keys).complete(anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void businessFailureReleasesKeyAndRethrows() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-2"));
        when(point.proceed()).thenThrow(new IllegalStateException("boom"));
        bind(validRequest());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("boom");
        verify(keys).release(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void redisFailurePropagatesInsteadOfPassingThrough() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenThrow(new IllegalStateException("redis down"));
        bind(validRequest());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("redis down");
        verify(point, never()).proceed();
    }

    @Test
    void quotedKeyIsNormalizedAndInvalidKeysRejected() throws Throwable {
        MockHttpServletRequest quoted = validRequest();
        quoted.removeHeader("Idempotency-Key");
        quoted.addHeader("Idempotency-Key", "\"abcdefgh\"");
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-q"));
        bind(quoted);
        aspect.around(point, annotation());
        verify(keys).acquire(eq("Sample.handle"), eq("tester"), eq("abcdefgh"), anyString());

        assertKeyRejected("short");
        assertKeyRejected("bad key!");
        assertKeyRejected("a".repeat(129));
    }

    @Test
    void invalidContentDigestRejected() {
        MockHttpServletRequest request = requestWithBody("{\"a\":1}");
        request.addHeader("Idempotency-Key", "abcdefgh");
        request.addHeader("Content-Digest", "sha256=abc");
        bind(request);

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void fingerprintCoversMethodUriAndQuery() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-f"));

        bind(validRequest());
        aspect.around(point, annotation());
        bind(validRequest());
        aspect.around(point, annotation());

        MockHttpServletRequest changed = validRequest();
        changed.setQueryString("a=2");
        changed.setMethod("PUT");
        bind(changed);
        aspect.around(point, annotation());

        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(keys, org.mockito.Mockito.times(3))
            .acquire(anyString(), anyString(), anyString(), captor.capture());
        assertThat(captor.getAllValues().get(0)).isEqualTo(captor.getAllValues().get(1));
        assertThat(captor.getAllValues().get(2)).isNotEqualTo(captor.getAllValues().get(0));
    }

    @Test
    void disabledOrNonWebCallProceedsWithoutRedis() throws Throwable {
        RequestContextHolder.resetRequestAttributes();
        assertThat(aspect.around(point, annotation())).isEqualTo("ok");
        verify(keys, never()).acquire(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void completeFailureDoesNotBreakSuccess() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-c"));
        doThrow(new IllegalStateException("redis write down"))
            .when(keys).complete(anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
        bind(validRequest());

        assertThat(aspect.around(point, annotation())).isEqualTo("ok");
        verify(point).proceed();
    }

    @Test
    void releaseFailureDoesNotMaskBusinessException() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-r"));
        when(point.proceed()).thenThrow(new IllegalStateException("boom"));
        doThrow(new IllegalStateException("release down"))
            .when(keys).release(anyString(), anyString(), anyString(), anyString(), anyString());
        bind(validRequest());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("boom");
    }

    @Test
    void voidMethodReplayReturnsNull() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.duplicate("\"ignored\""));
        Method method = Sample.class.getDeclaredMethod("voidHandle");
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(method);
        when(point.getSignature()).thenReturn(signature);
        bind(validRequest());

        assertThat(aspect.around(point, annotationOf(method))).isNull();
        verify(point, never()).proceed();
    }

    @Test
    void boxedVoidReplayReturnsNull() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.duplicate("\"ignored\""));
        Method method = Sample.class.getDeclaredMethod("boxedHandle");
        bindMethod(method);
        bind(validRequest());

        assertThat(aspect.around(point, annotationOf(method))).isNull();
    }

    @Test
    void disabledAnnotationBypassesIdempotency() throws Throwable {
        Method method = Sample.class.getDeclaredMethod("disabledHandle");
        bindMethod(method);
        bind(validRequest());

        assertThat(aspect.around(point, annotationOf(method))).isEqualTo("ok");
        verify(point).proceed();
        verify(keys, never()).acquire(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void customScopeAndAnonymousUser() throws Throwable {
        IdempotencyKeyAspect anonymousAspect = new IdempotencyKeyAspect(keys, () -> null, properties, json);
        Method method = Sample.class.getDeclaredMethod("scopedHandle");
        bindMethod(method);
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-s"));
        bind(validRequest());

        anonymousAspect.around(point, annotationOf(method));

        verify(keys).acquire(eq("custom:scope"), eq("anonymous"), eq("abcdefgh"), anyString());
    }

    @Test
    void blankKeyRejected() {
        MockHttpServletRequest request = validRequest();
        request.removeHeader("Idempotency-Key");
        request.addHeader("Idempotency-Key", "   ");
        bind(request);

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void boundaryKeyLengthsAccepted() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-b"));
        assertKeyAccepted("a".repeat(8));
        assertKeyAccepted("b".repeat(128));
    }

    @Test
    void bodylessRequestNeedsNoDigest() throws Throwable {
        MockHttpServletRequest request = requestWithoutBody();
        request.addHeader("Idempotency-Key", "abcdefgh");
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-n"));
        bind(request);

        assertThat(aspect.around(point, annotation())).isEqualTo("ok");
    }

    @Test
    void transferEncodingRequiresDigest() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/test");
        request.addHeader("Transfer-Encoding", "chunked");
        request.addHeader("Idempotency-Key", "abcdefgh");
        bind(request);

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void http2UnknownLengthRequiresDigest() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/test");
        request.setProtocol("HTTP/2.0");
        request.addHeader("Idempotency-Key", "abcdefgh");
        bind(request);

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void fingerprintIsHexAndCoversDigestAndUri() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-h"));

        bind(validRequest());
        aspect.around(point, annotation());

        MockHttpServletRequest otherDigest = validRequest();
        otherDigest.removeHeader("Content-Digest");
        otherDigest.addHeader("Content-Digest", digest("{\"b\":2}"));
        bind(otherDigest);
        aspect.around(point, annotation());

        MockHttpServletRequest otherUri = validRequest();
        otherUri.setRequestURI("/other");
        bind(otherUri);
        aspect.around(point, annotation());

        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(keys, org.mockito.Mockito.times(3))
            .acquire(anyString(), anyString(), anyString(), captor.capture());
        assertThat(captor.getAllValues()).allMatch(v -> v.matches("[0-9a-f]{64}"));
        assertThat(captor.getAllValues().get(1)).isNotEqualTo(captor.getAllValues().get(0));
        assertThat(captor.getAllValues().get(2)).isNotEqualTo(captor.getAllValues().get(0));
    }

    @Test
    void zeroLengthPostNeedsNoDigest() throws Throwable {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/test");
        request.setContent(new byte[0]);
        request.addHeader("Idempotency-Key", "abcdefgh");
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-z"));
        bind(request);

        assertThat(aspect.around(point, annotation())).isEqualTo("ok");
    }

    @Test
    void fingerprintSeparatesMethodAndQuery() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.firstTime("exec-m"));

        bind(validRequest());
        aspect.around(point, annotation());

        MockHttpServletRequest otherMethod = validRequest();
        otherMethod.setMethod("PUT");
        bind(otherMethod);
        aspect.around(point, annotation());

        MockHttpServletRequest otherQuery = validRequest();
        otherQuery.setQueryString("x=1");
        bind(otherQuery);
        aspect.around(point, annotation());

        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(keys, org.mockito.Mockito.times(3))
            .acquire(anyString(), anyString(), anyString(), captor.capture());
        assertThat(captor.getAllValues().get(1)).isNotEqualTo(captor.getAllValues().get(0));
        assertThat(captor.getAllValues().get(2)).isNotEqualTo(captor.getAllValues().get(0));
    }

    private void assertKeyAccepted(String key) throws Throwable {
        MockHttpServletRequest request = validRequest();
        request.removeHeader("Idempotency-Key");
        request.addHeader("Idempotency-Key", key);
        bind(request);
        aspect.around(point, annotation());
    }

    private void bindMethod(Method method) {
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(method);
        when(point.getSignature()).thenReturn(signature);
    }

    @Test
    void corruptCachedResultReturns500() throws Throwable {
        when(keys.acquire(anyString(), anyString(), anyString(), anyString()))
            .thenReturn(IdempotencyResult.duplicate("not-json"));
        bind(validRequest());

        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR));
    }

    private void assertKeyRejected(String key) {
        MockHttpServletRequest request = validRequest();
        request.removeHeader("Idempotency-Key");
        request.addHeader("Idempotency-Key", key);
        bind(request);
        assertThatThrownBy(() -> aspect.around(point, annotation()))
            .isInstanceOf(IdempotencyException.class)
            .satisfies(e -> assertThat(((IdempotencyException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    private Idempotent annotationOf(Method method) {
        return method.getAnnotation(Idempotent.class);
    }

    private Idempotent annotation() throws NoSuchMethodException {
        return Sample.class.getDeclaredMethod("handle").getAnnotation(Idempotent.class);
    }

    private MockHttpServletRequest requestWithoutBody() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/test");
        return request;
    }

    private MockHttpServletRequest requestWithBody(String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/test");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private MockHttpServletRequest validRequest() {
        MockHttpServletRequest request = requestWithBody("{\"a\":1}");
        request.addHeader("Idempotency-Key", "abcdefgh");
        request.addHeader("Content-Digest", digest("{\"a\":1}"));
        return request;
    }

    private void bind(MockHttpServletRequest request) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private String digest(String body) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(body.getBytes(StandardCharsets.UTF_8));
            return "sha-256=:" + Base64.getEncoder().encodeToString(hash) + ":";
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
