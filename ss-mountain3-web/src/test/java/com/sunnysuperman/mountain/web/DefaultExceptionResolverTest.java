package com.sunnysuperman.mountain.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.sunnysuperman.mountain.lang.exception.service.GenericServiceError;
import com.sunnysuperman.mountain.lang.exception.service.ServiceException;
import com.sunnysuperman.mountain.lang.model.ApiResult;
import com.sunnysuperman.mountain.lang.utils.Jsons;
import com.sunnysuperman.mountain.web.context.Context;
import com.sunnysuperman.mountain.web.context.ContextThreadLocal;
import com.sunnysuperman.validation.api.exception.ValidationsException;

import jakarta.validation.Valid;
import jakarta.validation.ValidationException;
import jakarta.validation.constraints.NotNull;

class DefaultExceptionResolverTest {
    @Test
    void reportsRequestBodyValidationAsArgumentErrorWithRequestContext() throws Exception {
        try (LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            var mvc = MockMvcBuilders.standaloneSetup(new TestController()).setValidator(validator)
                    .setHandlerExceptionResolvers(new TestExceptionResolver()).build();
            ContextThreadLocal.getInstance().set(new Context() {
            });
            try {
                var response = mvc.perform(post("/save").contentType(MediaType.APPLICATION_JSON).content("{}"))
                        .andReturn().getResponse();
                assertEquals(200, response.getStatus());
                Map<String, Object> result = Jsons.readForMap(response.getContentAsString());
                assertEquals(GenericServiceError.ILLEGAL_ARGUMENT.code(), result.get("errCode"));
                Map<?, ?> errorData = (Map<?, ?>) result.get("errData");
                assertEquals("contactPhone", errorData.get("key"));
                assertEquals("contact phone is required", errorData.get("msg"));
            } finally {
                ContextThreadLocal.getInstance().remove();
            }
        }
    }

    @Test
    void reportsMissingMethodArgumentWithCustomMessage() throws Exception {
        try (LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean()) {
            validator.afterPropertiesSet();
            var mvc = MockMvcBuilders.standaloneSetup(new TestController()).setValidator(validator)
                    .setHandlerExceptionResolvers(new TestExceptionResolver()).build();
            ContextThreadLocal.getInstance().set(new Context() {
            });
            try {
                var result = mvc.perform(get("/get")).andReturn();
                assertInstanceOf(HandlerMethodValidationException.class, result.getResolvedException());
                var response = Jsons.readForMap(result.getResponse().getContentAsString());
                assertEquals(GenericServiceError.ILLEGAL_ARGUMENT.code(), response.get("errCode"));
                assertEquals(Map.of("key", "id", "msg", "id is required"), response.get("errData"));
                assertEquals(200, mvc.perform(get("/get").param("id", "1")).andReturn().getResponse().getStatus());
            } finally {
                ContextThreadLocal.getInstance().remove();
            }
        }
    }

    @Test
    void reportsManualAndJakartaValidationErrors() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setHandlerExceptionResolvers(new TestExceptionResolver()).build();

        var fieldResponse = mvc.perform(get("/manual-field")).andReturn().getResponse();
        assertEquals(200, fieldResponse.getStatus());
        var fieldResult = Jsons.readForMap(fieldResponse.getContentAsString());
        assertEquals(GenericServiceError.ILLEGAL_ARGUMENT.code(), fieldResult.get("errCode"));
        assertEquals(Map.of("key", "contactPhone", "msg", "contact phone is required"), fieldResult.get("errData"));

        var requestResponse = mvc.perform(get("/manual-request")).andReturn().getResponse();
        assertEquals(200, requestResponse.getStatus());
        var requestResult = Jsons.readForMap(requestResponse.getContentAsString());
        assertEquals(GenericServiceError.ILLEGAL_ARGUMENT.code(), requestResult.get("errCode"));
        assertEquals(Map.of("key", "request", "msg", "invalid request"), requestResult.get("errData"));

        var jakartaResponse = mvc.perform(get("/jakarta-validation")).andReturn().getResponse();
        assertEquals(200, jakartaResponse.getStatus());
        var jakartaResult = Jsons.readForMap(jakartaResponse.getContentAsString());
        assertEquals(GenericServiceError.ILLEGAL_ARGUMENT.code(), jakartaResult.get("errCode"));
        assertEquals(Map.of("key", "invalid Jakarta constraint"), jakartaResult.get("errData"));
    }

    @Test
    void reportsMissingStaticResourceAsNotFound() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setHandlerExceptionResolvers(new TestExceptionResolver()).build();

        var response = mvc.perform(get("/missing-static-resource")).andReturn().getResponse();
        assertEquals(404, response.getStatus());
    }

    @Test
    void distinguishesRequestReadingFromResponseWritingErrors() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new TestController())
                .setHandlerExceptionResolvers(new TestExceptionResolver()).build();

        var badRequest = mvc.perform(post("/save").contentType(MediaType.APPLICATION_JSON).content("{")).andReturn()
                .getResponse();
        var argumentResult = Jsons.readForMap(badRequest.getContentAsString());
        assertEquals(GenericServiceError.ILLEGAL_ARGUMENT.code(), argumentResult.get("errCode"));
        assertEquals(Map.of("key", "request"), argumentResult.get("errData"));

        var writeFailure = mvc.perform(get("/unwritable")).andReturn().getResponse();
        var serverResult = Jsons.readForMap(writeFailure.getContentAsString());
        assertEquals(GenericServiceError.UNKNOWN_ERROR.code(), serverResult.get("errCode"));
    }

    @RestController
    static class TestController {
        @GetMapping("/get")
        public ApiResult<Long> get(@NotNull(message = "id is required") Long id) {
            return new ApiResult<>(ApiResult.SUCCESS_CODE, id);
        }

        @PostMapping("/save")
        public ApiResult<String> save(@Valid @RequestBody Input input) {
            return new ApiResult<>(ApiResult.SUCCESS_CODE, input.getContactPhone());
        }

        @GetMapping("/manual-field")
        public void manualField() {
            throw new ValidationsException("contactPhone", "contact phone is required");
        }

        @GetMapping("/manual-request")
        public void manualRequest() {
            throw new ValidationsException("invalid request");
        }

        @GetMapping("/jakarta-validation")
        public void jakartaValidation() {
            throw new ValidationException("invalid Jakarta constraint");
        }

        @GetMapping("/missing-static-resource")
        public void missingStaticResource() throws NoResourceFoundException {
            throw new NoResourceFoundException(HttpMethod.GET, "missing.png", "/missing.png");
        }

        @GetMapping("/unwritable")
        public void unwritable() {
            throw new HttpMessageNotWritableException("cannot write response");
        }
    }

    static class Input {
        @NotNull(message = "contact phone is required")
        private String contactPhone;

        public String getContactPhone() {
            return contactPhone;
        }

        public void setContactPhone(String contactPhone) {
            this.contactPhone = contactPhone;
        }
    }

    private static class TestExceptionResolver extends DefaultExceptionResolver {
        @Override
        protected Object exceptionToResult(ServiceException exception) {
            ApiResult<String> result = new ApiResult<>();
            result.setErrCode(exception.getErrorCode());
            result.setErrData(exception.getErrorData());
            return result;
        }
    }
}
