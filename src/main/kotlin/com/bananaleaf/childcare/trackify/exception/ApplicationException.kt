package com.bananaleaf.childcare.trackify.exception

sealed class ApplicationException(message: String) : RuntimeException(message)

class ValidationException(message: String) : ApplicationException(message)
class AuthenticationException(message: String) : ApplicationException(message)
class AuthorizationException(message: String) : ApplicationException(message)
class NotFoundException(message: String) : ApplicationException(message)
class ConflictException(message: String) : ApplicationException(message)
