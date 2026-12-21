package com.mindy.app.ui.i18n

import com.mindy.app.data.db.JobEntity
import com.mindy.app.data.db.Phase2Schema
import com.mindy.app.data.db.WalletEntity

/**
 * الاسم المزروع افتراضياً يظهر بلغة الواجهة الحالية.
 * التمييز بعلم مخزّن، لا بمطابقة النص: لو كتب المستخدم نفس الاسم العربي بنفسه
 * يفضل اسماً كتبه هو ويظهر كما هو، وما يتترجمش.
 */
fun jobDisplayName(job: JobEntity): String =
    if (job.usesDefaultName) tr(Phase2Schema.DEFAULT_JOB_NAME) else job.name

fun walletDisplayName(wallet: WalletEntity): String =
    if (wallet.usesDefaultName) tr(Phase2Schema.DEFAULT_WALLET_NAME) else wallet.name
