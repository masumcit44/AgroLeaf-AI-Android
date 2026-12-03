package org.agroleaf.app.ui.common.states

import org.agroleaf.app.R

/** Primary recovery action suggested for an [AppError]. */
enum class ErrorRecoveryAction {
    RETRY,
    CHOOSE_ANOTHER_PHOTO,
}

/**
 * APP-UI-003 error states shown across capture, quality, and inference screens.
 * Each state maps to localized Bangla/English title, explanation, and recovery action strings.
 */
enum class AppError(
    val titleRes: Int,
    val messageRes: Int,
    val actionRes: Int,
    val primaryAction: ErrorRecoveryAction,
) {
    MODEL_LOAD_FAILED(
        titleRes = R.string.states_error_model_load_title,
        messageRes = R.string.states_error_model_load_message,
        actionRes = R.string.states_error_model_load_action,
        primaryAction = ErrorRecoveryAction.RETRY,
    ),
    IMAGE_UNREADABLE(
        titleRes = R.string.states_error_image_unreadable_title,
        messageRes = R.string.states_error_image_unreadable_message,
        actionRes = R.string.states_error_image_unreadable_action,
        primaryAction = ErrorRecoveryAction.CHOOSE_ANOTHER_PHOTO,
    ),
    PERMISSION_DENIED(
        titleRes = R.string.states_error_permission_denied_title,
        messageRes = R.string.states_error_permission_denied_message,
        actionRes = R.string.states_error_permission_denied_action,
        primaryAction = ErrorRecoveryAction.RETRY,
    ),
    OUT_OF_MEMORY(
        titleRes = R.string.states_error_out_of_memory_title,
        messageRes = R.string.states_error_out_of_memory_message,
        actionRes = R.string.states_error_out_of_memory_action,
        primaryAction = ErrorRecoveryAction.RETRY,
    ),
    STORAGE_FULL(
        titleRes = R.string.states_error_storage_full_title,
        messageRes = R.string.states_error_storage_full_message,
        actionRes = R.string.states_error_storage_full_action,
        primaryAction = ErrorRecoveryAction.RETRY,
    ),
}
