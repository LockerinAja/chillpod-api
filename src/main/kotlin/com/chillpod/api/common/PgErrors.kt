package com.chillpod.api.common

import java.sql.SQLException

fun Throwable.isExclusionViolation(): Boolean =
    generateSequence(this) { e -> e.cause?.takeIf { it !== e } }
        .any { it is SQLException && it.sqlState == "23P01" }
