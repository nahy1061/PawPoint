package com.example.pawpoint.util;

import android.content.Context;

import com.example.pawpoint.R;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.firestore.FirebaseFirestoreException;

/**
 * Turns Firebase error codes into friendly messages.
 * The code -> resource mapping is pure Java so it can be unit tested.
 */
public final class AuthErrorMapper {

    private AuthErrorMapper() {
    }

    /** Maps Firebase error codes to a short string to show near the form. */
    public static String message(Context context, Exception e) {
        String code = null;
        if (e instanceof FirebaseAuthException) {
            code = ((FirebaseAuthException) e).getErrorCode();
        } else if (e instanceof FirebaseNetworkException) {
            code = "ERROR_NETWORK_REQUEST_FAILED";
        } else if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code c = ((FirebaseFirestoreException) e).getCode();
            if (c == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return context.getString(R.string.error_permission_denied);
            }
            if (c == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return context.getString(R.string.error_network);
            }
        }
        return context.getString(resForCode(code));
    }

    /** Login / register error mapping. */
    public static int resForCode(String code) {
        if (code == null) {
            return R.string.error_auth_generic;
        }
        switch (code) {
            case "ERROR_INVALID_EMAIL":
                return R.string.error_email;
            case "ERROR_WRONG_PASSWORD":
            case "ERROR_INVALID_CREDENTIAL":
            case "ERROR_USER_NOT_FOUND":
                return R.string.error_invalid_credentials;
            case "ERROR_EMAIL_ALREADY_IN_USE":
                return R.string.error_email_taken;
            case "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL":
            case "ERROR_CREDENTIAL_ALREADY_IN_USE":
                return R.string.error_google_email_exists;
            case "ERROR_WEAK_PASSWORD":
                return R.string.error_password_rule;
            case "ERROR_NETWORK_REQUEST_FAILED":
                return R.string.error_network;
            case "ERROR_TOO_MANY_REQUESTS":
                return R.string.error_auth_too_many;
            case "ERROR_USER_DISABLED":
                return R.string.error_auth_disabled;
            case "ERROR_OPERATION_NOT_ALLOWED":
                return R.string.error_auth_provider_disabled;
            default:
                return R.string.error_auth_generic;
        }
    }

    /** Forgot-password page: "user not found" can point at the email field. */
    public static int resetResForCode(String code) {
        if ("ERROR_USER_NOT_FOUND".equals(code)) {
            return R.string.error_email_not_found;
        }
        return resForCode(code);
    }
}
