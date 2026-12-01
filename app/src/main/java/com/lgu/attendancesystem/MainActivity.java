package com.lgu.attendancesystem;

import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        dbHelper = DatabaseHelper.getInstance(this);

        // Check if user is already logged in via local SharedPreferences session
        SharedPreferences prefs = getSharedPreferences("LGU_Session", MODE_PRIVATE);
        String savedRole = prefs.getString("role", null);
        long savedUserId = prefs.getLong("user_id", -1);
        if (savedRole != null && savedUserId != -1) {
            redirectByRole(savedRole);
            return;
        }

        EditText etUsername = findViewById(R.id.etUsername);
        EditText etPassword = findViewById(R.id.etPassword);
        Button btnLogin = findViewById(R.id.btnLogin);
        TextView tvGoRegister = findViewById(R.id.tvGoRegister);
        TextView tvForgotPassword = findViewById(R.id.tvForgotPassword);

        btnLogin.setOnClickListener(v -> {
            String username = etUsername.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter both username and password.", Toast.LENGTH_SHORT).show();
                return;
            }

            btnLogin.setEnabled(false);
            btnLogin.setText("VERIFYING...");

            // Check credentials using local DatabaseHelper (SQLite)
            Cursor cursor = dbHelper.authenticateUser(username, password);
            if (cursor != null && cursor.moveToFirst()) {
                long userId = cursor.getLong(cursor.getColumnIndexOrThrow("user_id"));
                String fullName = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
                String roleCode = cursor.getString(cursor.getColumnIndexOrThrow("role_code"));
                long barangayId = cursor.getLong(cursor.getColumnIndexOrThrow("barangay_id"));
                String barangayName = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
                cursor.close();

                // Save user session into SharedPreferences
                prefs.edit()
                        .putLong("user_id", userId)
                        .putString("full_name", fullName)
                        .putString("username", username)
                        .putString("role", roleCode)
                        .putLong("barangay_id", barangayId)
                        .putString("barangay_name", barangayName != null ? barangayName : "")
                        .apply();

                Toast.makeText(MainActivity.this, "Welcome " + fullName + "!", Toast.LENGTH_SHORT).show();
                redirectByRole(roleCode);
            } else {
                if (cursor != null) cursor.close();
                btnLogin.setEnabled(true);
                btnLogin.setText("Sign In →");
                Toast.makeText(MainActivity.this, "Invalid username or password.", Toast.LENGTH_LONG).show();
            }
        });

        tvGoRegister.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, RegisterActivity.class));
        });

        tvForgotPassword.setOnClickListener(v -> {
            Toast.makeText(this, "Please contact the HRMO Admin to reset your password.", Toast.LENGTH_LONG).show();
        });
    }

    private void redirectByRole(String roleCode) {
        if ("HRMO_ADMIN".equals(roleCode)) {
            startActivity(new Intent(MainActivity.this, DashboardActivity.class));
        } else if ("COORDINATOR".equals(roleCode)) {
            startActivity(new Intent(MainActivity.this, CoordinatorActivity.class));
        } else if ("WATCHMAN".equals(roleCode)) {
            startActivity(new Intent(MainActivity.this, WatchmanActivity.class));
        } else if ("CFW_WORKER".equals(roleCode)) {
            startActivity(new Intent(MainActivity.this, CfwActivity.class));
        }
        finish();
    }
}