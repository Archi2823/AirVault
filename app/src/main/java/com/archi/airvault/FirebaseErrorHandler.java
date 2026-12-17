
package com.archi.airvault;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FirebaseFirestoreException;

public class FirebaseErrorHandler {

    private FirebaseErrorHandler() {
    }

    public static String getMessage(Exception exception) {

        if (exception == null) {
            return "Something went wrong. Please try again.";
        }

        if (exception instanceof FirebaseNetworkException) {
            return "Network error. Please check your internet connection.";
        }

        if (exception instanceof FirebaseAuthInvalidCredentialsException) {
            return "Invalid email or password.";
        }

        if (exception instanceof FirebaseAuthInvalidUserException) {
            return "This user account does not exist or is disabled.";
        }

        if (exception instanceof FirebaseAuthUserCollisionException) {
            return "An account already exists with this email.";
        }

        if (exception instanceof FirebaseAuthWeakPasswordException) {
            return "Please choose a stronger password.";
        }


        if (exception instanceof FirebaseFirestoreException) {

            FirebaseFirestoreException firestoreException =
                    (FirebaseFirestoreException) exception;

            switch (firestoreException.getCode()) {

                case PERMISSION_DENIED:
                    return "You do not have permission to perform this operation.";

                case UNAVAILABLE:
                    return "Database is temporarily unavailable. Please try again.";

                case NOT_FOUND:
                    return "Requested information was not found.";

                case DEADLINE_EXCEEDED:
                    return "Request timed out. Please try again.";

                default:
                    return "Unable to access database. Please try again.";
            }
        }

        return "Something went wrong. Please try again.";
    }
}
