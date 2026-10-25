package com.andreas.smartmoney.domain.usecase

import org.junit.Assert.assertTrue

internal fun ok(raw: String): List<DebtJsonImport.Item> {
    val result = DebtJsonImport.parse(raw)
    assertTrue("harus sah, dapat: $result", result is DebtJsonImport.ParseResult.Ok)
    return (result as DebtJsonImport.ParseResult.Ok).items
}

internal fun invalid(raw: String): List<DebtJsonImport.Problem> {
    val result = DebtJsonImport.parse(raw)
    assertTrue("harus ditolak, dapat: $result", result is DebtJsonImport.ParseResult.Invalid)
    return (result as DebtJsonImport.ParseResult.Invalid).problems
}
