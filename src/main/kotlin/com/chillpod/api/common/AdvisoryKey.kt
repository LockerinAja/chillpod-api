package com.chillpod.api.common

import java.util.*

fun UUID.advisoryKey(): Long = mostSignificantBits xor leastSignificantBits
