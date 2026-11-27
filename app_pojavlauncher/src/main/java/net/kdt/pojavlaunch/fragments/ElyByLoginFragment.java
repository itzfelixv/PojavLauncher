package net.kdt.pojavlaunch.fragments;

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;

/** Login screen for Ely.by Yggdrasil accounts (with optional 2FA code). */
public class ElyByLoginFragment extends Fragment {
    public static final String TAG = "ELYBY_LOGIN_FRAGMENT";

    private EditText mEmailEditText;
    private EditText mPasswordEditText;
    private EditText mTwoFactorEditText;

    public ElyByLoginFragment() {
        super(R.layout.fragment_elyby_login);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        mEmailEditText = view.findViewById(R.id.elyby_edit_email);
        mPasswordEditText = view.findViewById(R.id.elyby_edit_password);
        mTwoFactorEditText = view.findViewById(R.id.elyby_edit_2fa);

        view.findViewById(R.id.elyby_login_button).setOnClickListener(v -> {
            String username = mEmailEditText.getText().toString().trim();
            String password = mPasswordEditText.getText().toString();
            String totp = mTwoFactorEditText.getText().toString().trim();

            if (username.isEmpty()) {
                mEmailEditText.setError(getString(R.string.global_error_field_empty));
            }
            if (password.isEmpty()) {
                mPasswordEditText.setError(getString(R.string.global_error_field_empty));
            }
            if (username.isEmpty()) {
                mEmailEditText.requestFocus();
                return;
            }
            if (password.isEmpty()) {
                mPasswordEditText.requestFocus();
                return;
            }

            if (!totp.isEmpty()) {
                password = password + ":" + totp;
            }

            ExtraCore.setValue(ExtraConstants.ELYBY_LOGIN_TODO, new String[]{ username, password });
            Tools.backToMainMenu(requireActivity());
        });
    }
}
