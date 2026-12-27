package cn.yingyya.android.toki.core.otp

import cn.yingyya.android.toki.core.time.TimeProvider
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OTP @Inject constructor(val timeProvider: TimeProvider)