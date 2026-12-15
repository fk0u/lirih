package id.biz.litexly.lirih.app.core.mvi

/** Marker for immutable screen state rendered by Compose UI. */
interface UiState

/** Marker for user actions or lifecycle events dispatched into a feature ViewModel. */
interface UiIntent

/** Marker for one-shot side effects (navigation, haptics, transient warnings). */
interface UiEffect
