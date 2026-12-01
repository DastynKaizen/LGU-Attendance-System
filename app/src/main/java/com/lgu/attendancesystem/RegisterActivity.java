package com.lgu.attendancesystem;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.lgu.attendancesystem.network.ImgBBApi;
import com.lgu.attendancesystem.network.ImgBBClient;
import com.lgu.attendancesystem.network.ImgBBResponse;

import java.io.ByteArrayOutputStream;
import java.util.List;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import android.util.Base64;

public class RegisterActivity extends AppCompatActivity {

    private ImageView imgProfilePreview;
    private Bitmap capturedProfileBitmap = null;
    private static final int CAMERA_PROFILE_CODE = 300;
    private static final String IMGBB_API_KEY = "91787bafe3834b57be4bebab9d403526";

    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        dbHelper = DatabaseHelper.getInstance(this);

        imgProfilePreview = findViewById(R.id.imgProfilePreview);
        Button btnCaptureProfile = findViewById(R.id.btnCaptureProfile);

        EditText etName = findViewById(R.id.etRegFullName);
        EditText etAge = findViewById(R.id.etRegAge);
        EditText etAddress = findViewById(R.id.etRegAddress);
        Spinner spinnerRole = findViewById(R.id.spinnerRole);
        Spinner spinnerBarangay = findViewById(R.id.spinnerBarangay);
        EditText etUser = findViewById(R.id.etRegUsername);
        EditText etPass = findViewById(R.id.etRegPassword);
        Button btnRegister = findViewById(R.id.btnSubmitRegister);

        // Remove HRMO_ADMIN so users cannot register it.
        String[] roles = {"COORDINATOR", "WATCHMAN", "CFW_WORKER"};
        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, roles);
        spinnerRole.setAdapter(roleAdapter);

        String[] barangays = {
                "Bagontaas", "Banlag", "Barobo", "Batangan", "Catumbalon", "Colonia", "Concepcion",
                "Dagat-Kidavao", "Guinoyuran", "Kahapunan", "Laligan", "Lilingayon",
                "Lourdes", "Lumbayao", "Lumbo", "Lurogan (Lurugan)", "Maapag",
                "Mabuhay", "Mailag", "Mount Nebo (Mt. Nebo)", "Nabago", "Pinatilan",
                "Poblacion (City Proper)", "San Carlos", "San Isidro", "Sinabuagan",
                "Sinayawan", "Sugod", "Tongantongan", "Tugaya", "Vintar"
        };
        ArrayAdapter<String> brgyAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, barangays);
        spinnerBarangay.setAdapter(brgyAdapter);

        btnCaptureProfile.setOnClickListener(v -> {
            if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PROFILE_CODE);
            } else {
                Intent cameraIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                startActivityForResult(cameraIntent, CAMERA_PROFILE_CODE);
            }
        });

        btnRegister.setOnClickListener(v -> {
            String name = etName.getText().toString().trim();
            String ageStr = etAge.getText().toString().trim();
            String address = etAddress.getText().toString().trim();
            String role = spinnerRole.getSelectedItem().toString();
            String barangayName = spinnerBarangay.getSelectedItem().toString();
            String user = etUser.getText().toString().trim();
            String pass = etPass.getText().toString().trim();

            if (name.isEmpty() || ageStr.isEmpty() || address.isEmpty() || user.isEmpty() || pass.isEmpty()) {
                Toast.makeText(this, "Please fill all fields!", Toast.LENGTH_SHORT).show();
                return;
            }
            if (pass.length() < 6) {
                Toast.makeText(this, "Password must be at least 6 characters!", Toast.LENGTH_SHORT).show();
                return;
            }

            if (capturedProfileBitmap == null) {
                Toast.makeText(this, "Please capture an ID Photo!", Toast.LENGTH_SHORT).show();
                return;
            }

            btnRegister.setEnabled(false);
            btnRegister.setText("Uploading Photo...");

            // First upload the image to ImgBB
            uploadProfileAndRegister(capturedProfileBitmap, name, ageStr, address, role, barangayName, user, pass, btnRegister);
        });
    }

    private void uploadProfileAndRegister(Bitmap bitmap, String name, String ageStr, String address, String role, String barangayName, String user, String pass, Button btnRegister) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, baos);
            byte[] imageBytes = baos.toByteArray();
            String base64Image = Base64.encodeToString(imageBytes, Base64.DEFAULT);

            ImgBBApi api = ImgBBClient.getClient().create(ImgBBApi.class);
            Call<ImgBBResponse> call = api.uploadImage(IMGBB_API_KEY, base64Image);

            call.enqueue(new Callback<ImgBBResponse>() {
                @Override
                public void onResponse(Call<ImgBBResponse> call, Response<ImgBBResponse> response) {
                    String photoUrl = "";
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess()) {
                        photoUrl = response.body().getData().getUrl();
                    }
                    btnRegister.setText("Creating Account...");
                    registerWithLocalDatabase(name, ageStr, address, role, barangayName, user, pass, photoUrl, btnRegister);
                }

                @Override
                public void onFailure(Call<ImgBBResponse> call, Throwable t) {
                    btnRegister.setText("Creating Account...");
                    registerWithLocalDatabase(name, ageStr, address, role, barangayName, user, pass, "", btnRegister);
                }
            });
        } catch (Exception e) {
            btnRegister.setText("Creating Account...");
            registerWithLocalDatabase(name, ageStr, address, role, barangayName, user, pass, "", btnRegister);
        }
    }

    private void registerWithLocalDatabase(String name, String ageStr, String address, String role, String barangayName, String user, String pass, String photoUrl, Button btnRegister) {
        long barangayId = dbHelper.getBarangayIdByName(barangayName);
        if (barangayId == -1) barangayId = 1;

        int age = 0;
        try { age = Integer.parseInt(ageStr); } catch (Exception ignored) {}

        String empType = role.equals("COORDINATOR") ? "LGU Employee" : (role.equals("WATCHMAN") ? "Security Personnel" : "Community Field Worker");

        boolean success = dbHelper.insertUser(name, role, (int) barangayId, age, address, photoUrl, user, pass);
        if (success) {
            // SYNC TO SUPABASE CLOUD API (Note: user_id is omitted so Supabase auto-increments it)
            com.lgu.attendancesystem.model.User cloudUser = new com.lgu.attendancesystem.model.User(name, empType, role, barangayId, age, address, photoUrl, user, pass);
            com.lgu.attendancesystem.network.ApiClient.getClient().registerUser(cloudUser).enqueue(new Callback<>() {
                @Override
                public void onResponse(Call<List<com.lgu.attendancesystem.model.User>> call, Response<List<com.lgu.attendancesystem.model.User>> response) {
                    Toast.makeText(RegisterActivity.this, "Registration Successful & Synced to Cloud!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onFailure(Call<List<com.lgu.attendancesystem.model.User>> call, Throwable t) {
                    Toast.makeText(RegisterActivity.this, "Registration Saved Locally!", Toast.LENGTH_SHORT).show();
                    finish();
                }
            });
        } else {
            Toast.makeText(this, "Username already exists or registration failed.", Toast.LENGTH_LONG).show();
            btnRegister.setEnabled(true);
            btnRegister.setText("Register");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CAMERA_PROFILE_CODE && resultCode == RESULT_OK && data != null) {
            capturedProfileBitmap = (Bitmap) data.getExtras().get("data");
            imgProfilePreview.setImageBitmap(capturedProfileBitmap);
        }
    }
}