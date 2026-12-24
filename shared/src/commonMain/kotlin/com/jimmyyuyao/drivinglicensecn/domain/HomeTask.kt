package com.jimmyyuyao.drivinglicensecn.domain

import com.jimmyyuyao.drivinglicensecn.domain.bank.BankStatus
import com.jimmyyuyao.drivinglicensecn.domain.practice.PracticeView

enum class HomeTask { UNAVAILABLE, WAIT, RESUME_TEST, RESUME_PRACTICE, START }

/** Derive the call to action only after the journal and deadline have been checked. */
fun StudyState.homeTask(view: PracticeView, remaining: Int): HomeTask {
    if (snapshot.status != BankStatus.AVAILABLE) return HomeTask.UNAVAILABLE
    val data = view.confirmedFor(snapshot.version) ?: return HomeTask.WAIT
    return when {
        data.ledger.draft != null -> if (remaining > 0) HomeTask.RESUME_TEST else HomeTask.WAIT
        data.round != null -> HomeTask.RESUME_PRACTICE
        else -> HomeTask.START
    }
}
