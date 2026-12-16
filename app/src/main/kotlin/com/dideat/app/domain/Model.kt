package com.dideat.app.domain

import java.time.LocalDate

enum class MealType(val label: String) { BREAKFAST("Breakfast"), LUNCH("Lunch"), DINNER("Dinner") }

enum class MealStatus(val label: String) { HOME("Home"), OUTSIDE("Outside"), SKIPPED("Skipped") }

/** A logged meal. A (date, type) with no Meal is "not logged", which is never the same as skipped. */
data class Meal(val date: LocalDate, val type: MealType, val status: MealStatus)
