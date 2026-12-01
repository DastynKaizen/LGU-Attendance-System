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

            Cursor cursor = dbHelper.authenticateUser(username, password);
            if (cursor != null && cursor.moveToFirst()) {
                long userId = cursor.getLong(cursor.getColumnIndexOrThrow("user_id"));
                String fullName = cursor.getString(cursor.getColumnIndexOrThrow("full_name"));
                String roleCode = cursor.getString(cursor.getColumnIndexOrThrow("role_code"));
                long barangayId = cursor.getLong(cursor.getColumnIndexOrThrow("barangay_id"));
                String barangayName = cursor.getString(cursor.getColumnIndexOrThrow("barangay_name"));
                cursor.close();

                saveSessionAndRedirect(prefs, userId, fullName, username, roleCode, barangayId, barangayName);
            } else {
                if (cursor != null) cursor.close();
                // Query Supabase Cloud API
                com.lgu.attendancesystem.network.ApiClient.getClient().getUserByUsername("eq." + username).enqueue(new retrofit2.Callback<java.util.List<com.lgu.attendancesystem.model.User>>() {
                    @Override
                    public void onResponse(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.User>> call, retrofit2.Response<java.util.List<com.lgu.attendancesystem.model.User>> response) {
                        if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                            com.lgu.attendancesystem.model.User cloudUser = response.body().get(0);
                            if (password.equals(cloudUser.getPasswordHash())) {
                                dbHelper.insertUser(cloudUser.getFullName(), cloudUser.getRoleCode(), (int) cloudUser.getBarangayId(), cloudUser.getAge(), cloudUser.getAddress(), cloudUser.getProfilePhotoPath(), cloudUser.getUsername(), cloudUser.getPasswordHash());
                                String bName = dbHelper.getBarangayNameById(cloudUser.getBarangayId());
                                saveSessionAndRedirect(prefs, cloudUser.getUserId(), cloudUser.getFullName(), cloudUser.getUsername(), cloudUser.getRoleCode(), cloudUser.getBarangayId(), bName);
                                return;
                            }
                        }
                        btnLogin.setEnabled(true);
                        btnLogin.setText("Sign In →");
                        Toast.makeText(MainActivity.this, "Invalid username or password.", Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onFailure(retrofit2.Call<java.util.List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                        btnLogin.setEnabled(true);
                        btnLogin.setText("Sign In →");
                        Toast.makeText(MainActivity.this, "Invalid username or password.", Toast.LENGTH_LONG).show();
                    }
                });
            }
        });

        tvGoRegister.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, RegisterActivity.class));
        });

        tvForgotPassword.setOnClickListener(v -> {
            Toast.makeText(this, "Please contact the HRMO Admin to reset your password.", Toast.LENGTH_LONG).show();
        });
    }

    private void saveSessionAndRedirect(SharedPreferences prefs, long userId, String fullName, String username, String roleCode, long barangayId, String barangayName) {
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