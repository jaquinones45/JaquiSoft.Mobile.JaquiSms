package com.jaquisoft.jaquisms.core.di

import javax.inject.Qualifier

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultApiBaseUrl

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DiagnosticToken

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class WsPath