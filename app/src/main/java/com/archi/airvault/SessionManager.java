
package com.archi.airvault;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseUser;

public class SessionManager {

    private static final String PREF_NAME = "airvault_user_session";

    private static final String KEY_NAME = "user_name";
    private static final String KEY_EMAIL = "user_email";
    private static final String KEY_ROLE = "user_role";

    private final SharedPreferences preferences;

    public SessionManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void saveUserSession(String name, String email, String role) {

        preferences.edit()
                .putString(KEY_NAME, name)
                .putString(KEY_EMAIL, email)
                .putString(KEY_ROLE, role)
                .apply();
    }

    public String getUserName() {
        return preferences.getString(KEY_NAME, "");
    }

    public String getUserEmail() {
        return preferences.getString(KEY_EMAIL, "");
    }

    public String getUserRole() {
        return preferences.getString(KEY_ROLE, "");
    }

    public boolean isLoggedIn() {
        return FirebaseHelper.getAuth().getCurrentUser() != null;
    }

    public String getCurrentUserId() {

        FirebaseUser user = FirebaseHelper.getAuth().getCurrentUser();

        return user != null ? user.getUid() : null;
    }

    public void clearSession() {

        preferences.edit()
                .clear()
                .apply();

        FirebaseHelper.getAuth().signOut();
    }
}
