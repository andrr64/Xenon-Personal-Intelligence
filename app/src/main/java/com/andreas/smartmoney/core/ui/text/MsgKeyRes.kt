package com.andreas.smartmoney.core.ui.text

import androidx.annotation.StringRes
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.MsgKey

/** Pemetaan kunci pesan ke resource. Dibangkitkan; jangan diubah manual. */
@StringRes
fun MsgKey.resId(): Int = when (this) {
    MsgKey.AI_ADDRESS_INVALID -> R.string.msg_ai_address_invalid
    MsgKey.AI_BASE_URL_HAS_QUERY -> R.string.msg_ai_base_url_has_query
    MsgKey.AI_BASE_URL_HAS_USERINFO -> R.string.msg_ai_base_url_has_userinfo
    MsgKey.AI_BASE_URL_INVALID -> R.string.msg_ai_base_url_invalid
    MsgKey.AI_BASE_URL_NOT_HTTPS -> R.string.msg_ai_base_url_not_https
    MsgKey.AI_BASE_URL_REQUIRED -> R.string.msg_ai_base_url_required
    MsgKey.AI_BASE_URL_TOO_LONG -> R.string.msg_ai_base_url_too_long
    MsgKey.AI_CLIENT_ERROR -> R.string.msg_ai_client_error
    MsgKey.AI_KEY_NOT_FOUND -> R.string.msg_ai_key_not_found
    MsgKey.AI_KEY_REJECTED -> R.string.msg_ai_key_rejected
    MsgKey.AI_MODELS_EMPTY -> R.string.msg_ai_models_empty
    MsgKey.AI_MODEL_NOT_FOUND -> R.string.msg_ai_model_not_found
    MsgKey.AI_MODEL_NOT_SELECTED -> R.string.msg_ai_model_not_selected
    MsgKey.AI_NETWORK -> R.string.msg_ai_network
    MsgKey.AI_POOL_ALL_FAILED -> R.string.msg_ai_pool_all_failed
    MsgKey.AI_POOL_COOLDOWN -> R.string.msg_ai_pool_cooldown
    MsgKey.AI_POOL_NO_KEY -> R.string.msg_ai_pool_no_key
    MsgKey.AI_POOL_OK -> R.string.msg_ai_pool_ok
    MsgKey.AI_QUOTA_EXHAUSTED -> R.string.msg_ai_quota_exhausted
    MsgKey.AI_RATE_LIMITED -> R.string.msg_ai_rate_limited
    MsgKey.AI_TEST_OK -> R.string.msg_ai_test_ok
    MsgKey.AI_TRANSIENT -> R.string.msg_ai_transient
    MsgKey.AMOUNT_NOT_POSITIVE -> R.string.msg_amount_not_positive
    MsgKey.AMOUNT_TOO_LARGE -> R.string.msg_amount_too_large
    MsgKey.BACKUP_API_KEY_INVALID -> R.string.msg_backup_api_key_invalid
    MsgKey.BACKUP_BALANCE_MISMATCH -> R.string.msg_backup_balance_mismatch
    MsgKey.BACKUP_CATEGORY_KIND_INVALID -> R.string.msg_backup_category_kind_invalid
    MsgKey.BACKUP_CATEGORY_KIND_MISMATCH -> R.string.msg_backup_category_kind_mismatch
    MsgKey.BACKUP_CATEGORY_MISSING -> R.string.msg_backup_category_missing
    MsgKey.BACKUP_CATEGORY_NAME_DUPLICATE -> R.string.msg_backup_category_name_duplicate
    MsgKey.BACKUP_CATEGORY_NAME_INVALID -> R.string.msg_backup_category_name_invalid
    MsgKey.BACKUP_CATEGORY_REQUIRED -> R.string.msg_backup_category_required
    MsgKey.BACKUP_DECRYPT_FAILED -> R.string.msg_backup_decrypt_failed
    MsgKey.BACKUP_FILE_CORRUPT -> R.string.msg_backup_file_corrupt
    MsgKey.BACKUP_FILE_INVALID -> R.string.msg_backup_file_invalid
    MsgKey.BACKUP_FILE_TOO_LARGE -> R.string.msg_backup_file_too_large
    MsgKey.BACKUP_ID_DUPLICATE -> R.string.msg_backup_id_duplicate
    MsgKey.BACKUP_NOTE_TOO_LONG -> R.string.msg_backup_note_too_long
    MsgKey.BACKUP_NOT_BACKUP_FILE -> R.string.msg_backup_not_backup_file
    MsgKey.BACKUP_PASSWORD_DIGITS_ONLY -> R.string.msg_backup_password_digits_only
    MsgKey.BACKUP_PASSWORD_TOO_SHORT -> R.string.msg_backup_password_too_short
    MsgKey.BACKUP_PROVIDER_INVALID -> R.string.msg_backup_provider_invalid
    MsgKey.BACKUP_SECRET_KIND_MISSING -> R.string.msg_backup_secret_kind_missing
    MsgKey.BACKUP_SECRET_REQUIRED -> R.string.msg_backup_secret_required
    MsgKey.BACKUP_TRANSFER_HAS_CATEGORY -> R.string.msg_backup_transfer_has_category
    MsgKey.BACKUP_TRANSFER_INCOMPLETE -> R.string.msg_backup_transfer_incomplete
    MsgKey.BACKUP_TRANSFER_TARGET_INVALID -> R.string.msg_backup_transfer_target_invalid
    MsgKey.BACKUP_TX_AMOUNT_INVALID -> R.string.msg_backup_tx_amount_invalid
    MsgKey.BACKUP_TX_DATA_INVALID -> R.string.msg_backup_tx_data_invalid
    MsgKey.BACKUP_TX_TYPE_INVALID -> R.string.msg_backup_tx_type_invalid
    MsgKey.BACKUP_TX_WALLET_MISSING -> R.string.msg_backup_tx_wallet_missing
    MsgKey.BACKUP_VERSION_NEWER -> R.string.msg_backup_version_newer
    MsgKey.BACKUP_VERSION_UNSUPPORTED -> R.string.msg_backup_version_unsupported
    MsgKey.BACKUP_WALLET_NAME_INVALID -> R.string.msg_backup_wallet_name_invalid
    MsgKey.BACKUP_WALLET_TYPE_INVALID -> R.string.msg_backup_wallet_type_invalid
    MsgKey.CATEGORY_ARCHIVED -> R.string.msg_category_archived
    MsgKey.CATEGORY_DELETE_SYSTEM -> R.string.msg_category_delete_system
    MsgKey.CATEGORY_NAME_TAKEN -> R.string.msg_category_name_taken
    MsgKey.CATEGORY_NOT_FOUND -> R.string.msg_category_not_found
    MsgKey.CATEGORY_REQUIRED -> R.string.msg_category_required
    MsgKey.CATEGORY_TARGET_NOT_FOUND -> R.string.msg_category_target_not_found
    MsgKey.CATEGORY_TRANSFER_KIND -> R.string.msg_category_transfer_kind
    MsgKey.CATEGORY_TRANSFER_REQUIRED -> R.string.msg_category_transfer_required
    MsgKey.CRED_BASE_URL_REQUIRED -> R.string.msg_cred_base_url_required
    MsgKey.CRED_KEY_TOO_SHORT -> R.string.msg_cred_key_too_short
    MsgKey.CRED_LABEL_EMPTY -> R.string.msg_cred_label_empty
    MsgKey.CRED_LABEL_TOO_LONG -> R.string.msg_cred_label_too_long
    MsgKey.KEY_LOST -> R.string.msg_key_lost
    MsgKey.LOCK_NOT_OPEN -> R.string.msg_lock_not_open
    MsgKey.LOCK_WAIT -> R.string.msg_lock_wait
    MsgKey.NAME_EMPTY -> R.string.msg_name_empty
    MsgKey.NAME_TOO_LONG -> R.string.msg_name_too_long
    MsgKey.NOTE_TOO_LONG -> R.string.msg_note_too_long
    MsgKey.PIN_COMMON -> R.string.msg_pin_common
    MsgKey.PIN_EMPTY -> R.string.msg_pin_empty
    MsgKey.PIN_LENGTH -> R.string.msg_pin_length
    MsgKey.PIN_PASSWORD_TOO_SHORT -> R.string.msg_pin_password_too_short
    MsgKey.PIN_REPEATED -> R.string.msg_pin_repeated
    MsgKey.PIN_SEQUENCE -> R.string.msg_pin_sequence
    MsgKey.PIN_WRONG -> R.string.msg_pin_wrong
    MsgKey.TX_CATEGORY_KIND_MISMATCH -> R.string.msg_tx_category_kind_mismatch
    MsgKey.TX_NOT_FOUND -> R.string.msg_tx_not_found
    MsgKey.TX_TARGET_NOT_TRANSFER -> R.string.msg_tx_target_not_transfer
    MsgKey.TX_TRANSFER_HAS_CATEGORY -> R.string.msg_tx_transfer_has_category
    MsgKey.TX_TRANSFER_SAME_WALLET -> R.string.msg_tx_transfer_same_wallet
    MsgKey.WALLET_ARCHIVED -> R.string.msg_wallet_archived
    MsgKey.WALLET_ARCHIVE_NOT_ZERO -> R.string.msg_wallet_archive_not_zero
    MsgKey.WALLET_NOT_FOUND -> R.string.msg_wallet_not_found
    MsgKey.WALLET_TARGET_ARCHIVED -> R.string.msg_wallet_target_archived
    MsgKey.WALLET_TARGET_NOT_FOUND -> R.string.msg_wallet_target_not_found
    MsgKey.WALLET_TARGET_REQUIRED -> R.string.msg_wallet_target_required
}
