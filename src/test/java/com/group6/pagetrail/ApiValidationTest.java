package com.group6.pagetrail;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** API layer: HTTP status codes and RFC 7807 error bodies. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiValidationTest {

    @MockitoBean RabbitTemplate rabbitTemplate;
    @Autowired MockMvc mvc;

    @Test
    void createBookReturns201WithLocation() throws Exception {
        mvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content("""
                {"isbn":"9780306406157","title":"API Book","author":"Tester","genre":"Test","publishedYear":2001,"initialCopies":2}"""))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.totalCopies").value(2));
    }

    @Test
    void invalidBookGives400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/books").contentType(MediaType.APPLICATION_JSON).content("""
                {"isbn":"abc","title":"","author":"X","publishedYear":1200}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.isbn").exists())
                .andExpect(jsonPath("$.fieldErrors.title").exists())
                .andExpect(jsonPath("$.fieldErrors.publishedYear").exists());
    }

    @Test
    void malformedJsonGives400() throws Exception {
        mvc.perform(post("/api/v1/loans").contentType(MediaType.APPLICATION_JSON).content("{memberId: oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_JSON"));
    }

    @Test
    void unknownMemberGives404() throws Exception {
        mvc.perform(get("/api/v1/members/99999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
    }

    @Test
    void invalidEmailGives400() throws Exception {
        mvc.perform(post("/api/v1/members").contentType(MediaType.APPLICATION_JSON).content("""
                {"fullName":"Valid Name","email":"not-an-email"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void invalidLoanStatusFilterGives422() throws Exception {
        mvc.perform(get("/api/v1/loans?status=FLYING"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS"));
    }
}
