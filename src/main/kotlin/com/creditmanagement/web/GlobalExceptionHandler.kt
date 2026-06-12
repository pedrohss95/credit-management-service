package com.creditmanagement.web

import com.creditmanagement.domain.exception.InsufficientBalanceException
import com.creditmanagement.domain.exception.PartnerNotFoundException
import com.creditmanagement.domain.exception.TransactionNotFoundException
import jakarta.validation.ConstraintViolationException
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.MissingRequestHeaderException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * Translates exceptions into RFC 7807 ProblemDetail responses, keeping HTTP concerns out of the
 * controllers and services and giving every error a consistent shape.
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(PartnerNotFoundException::class, TransactionNotFoundException::class)
    fun handleNotFound(ex: RuntimeException): ProblemDetail =
        problem(HttpStatus.NOT_FOUND, "Resource not found", ex.message)

    @ExceptionHandler(InsufficientBalanceException::class)
    fun handleInsufficientBalance(ex: InsufficientBalanceException): ProblemDetail =
        problem(HttpStatus.UNPROCESSABLE_ENTITY, "Insufficient balance", ex.message)

    @ExceptionHandler(MissingRequestHeaderException::class)
    fun handleMissingHeader(ex: MissingRequestHeaderException): ProblemDetail =
        problem(HttpStatus.BAD_REQUEST, "Missing header", ex.message)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ProblemDetail {
        val errors = ex.bindingResult.fieldErrors.map { "${it.field}: ${it.defaultMessage}" }
        return problem(HttpStatus.BAD_REQUEST, "Validation failed", "One or more fields are invalid")
            .apply { setProperty("errors", errors) }
    }

    @ExceptionHandler(ConstraintViolationException::class)
    fun handleConstraintViolation(ex: ConstraintViolationException): ProblemDetail =
        problem(HttpStatus.BAD_REQUEST, "Validation failed", ex.message)

    private fun problem(status: HttpStatus, title: String, detail: String?): ProblemDetail =
        ProblemDetail.forStatusAndDetail(status, detail ?: title).apply { this.title = title }
}
