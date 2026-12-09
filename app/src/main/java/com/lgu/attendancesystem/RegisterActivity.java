package com.lgu.attendancesystem;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Base64;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.lgu.attendancesystem.model.User;
import com.lgu.attendancesystem.network.ApiClient;
import com.lgu.attendancesystem.network.ImgBBApi;
import com.lgu.attendancesystem.network.ImgBBClient;
import com.lgu.attendancesystem.network.ImgBBResponse;

import java.io.ByteArrayOutputStream;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {

    private ImageView imgProfilePreview;
    private Bitmap capturedProfileBitmap = null;
    private static final int CAMERA_PROFILE_CODE = 300;

    private DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        dbHelper = DatabaseHelper.getInstance(this);

        imgProfilePreview = findViewById(R.id.imgProfilePreview);
        Button btnCaptureProfile = findViewById(R.id.btnCaptureProfile);

        EditText etName = findViewById(R.id.etRegFullName);
        EditText etBirthday = findViewById(R.id.etRegBirthday);
        EditText etAge = findViewById(R.id.etRegAge);
        EditText etContactNo = findViewById(R.id.etRegContactNo);
        EditText etAddress = findViewById(R.id.etRegAddress);
        Spinner spinnerCivilStatus = findViewById(R.id.spinnerCivilStatus);
        Spinner spinnerRole = findViewById(R.id.spinnerRole);
        Spinner spinnerBarangay = findViewById(R.id.spinnerBarangay);
        EditText etUser = findViewById(R.id.etRegUsername);
        EditText etPass = findViewById(R.id.etRegPassword);
        Button btnRegister = findViewById(R.id.btnSubmitRegister);

        // Date Picker for Birthday
        if (etBirthday != null) {
            etBirthday.setOnClickListener(v -> {
                Calendar cal = Calendar.getInstance();
                int year = cal.get(Calendar.YEAR) - 20;
                int month = cal.get(Calendar.MONTH);
                int day = cal.get(Calendar.DAY_OF_MONTH);

                DatePickerDialog dpd = new DatePickerDialog(RegisterActivity.this, (view, selectedYear, selectedMonth, selectedDay) -> {
                    String bdayStr = String.format(Locale.US, "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay);
                    etBirthday.setText(bdayStr);

                    Calendar today = Calendar.getInstance();
                    int ageVal = today.get(Calendar.YEAR) - selectedYear;
                    if (today.get(Calendar.DAY_OF_YEAR) < cal.get(Calendar.DAY_OF_YEAR)) {
                        ageVal--;
                    }
                    if (ageVal < 0) ageVal = 0;
                    if (etAge != null) etAge.setText(String.valueOf(ageVal));
                }, year, month, day);
                dpd.show();
            });
        }

        // Civil Status Adapter
        String[] civilStatuses = {"Single", "Married", "Widowed", "Separated"};
        ArrayAdapter<String> civilAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, civilStatuses);
        if (spinnerCivilStatus != null) spinnerCivilStatus.setAdapter(civilAdapter);

        // Remove HRMO_ADMIN so users cannot register it.
        String[] roles = {"COORDINATOR", "WATCHMAN", "CFW_WORKER"};
        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, roles);
        if (spinnerRole != null) spinnerRole.setAdapter(roleAdapter);

        String[] barangays = {
                "Bagontaas", "Banlag", "Barobo", "Batangan", "Catumbalon", "Colonia", "Concepcion",
                "Dagat-Kidavao", "Guinoyuran", "Kahapunan", "Laligan", "Lilingayon",
                "Lourdes", "Lumbayao", "Lumbo", "Lurogan (Lurugan)", "Maapag",
                "Mabuhay", "Mailag", "Mount Nebo (Mt. Nebo)", "Nabago", "Pinatilan",
                "Poblacion (City Proper)", "San Carlos", "San Isidro", "Sinabuagan",
                "Sinayawan", "Sugod", "Tongantongan", "Tugaya", "Vintar"
        };
        ArrayAdapter<String> brgyAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, barangays);
        if (spinnerBarangay != null) spinnerBarangay.setAdapter(brgyAdapter);

        if (btnCaptureProfile != null) {
            btnCaptureProfile.setOnClickListener(v -> {
                if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PROFILE_CODE);
                } else {
                    Intent cameraIntent = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                    startActivityForResult(cameraIntent, CAMERA_PROFILE_CODE);
                }
            });
        }

        if (btnRegister != null) {
            btnRegister.setOnClickListener(v -> {
                if (etName == null || etBirthday == null || etAge == null || etContactNo == null || etAddress == null || etUser == null || etPass == null) return;
                String name = etName.getText().toString().trim();
                String birthday = etBirthday.getText().toString().trim();
                String ageStr = etAge.getText().toString().trim();
                String contactNo = etContactNo.getText().toString().trim();
                String address = etAddress.getText().toString().trim();
                String civilStatus = (spinnerCivilStatus != null && spinnerCivilStatus.getSelectedItem() != null) ? spinnerCivilStatus.getSelectedItem().toString() : "Single";
                String role = (spinnerRole != null && spinnerRole.getSelectedItem() != null) ? spinnerRole.getSelectedItem().toString() : "CFW_WORKER";
                String barangayName = (spinnerBarangay != null && spinnerBarangay.getSelectedItem() != null) ? spinnerBarangay.getSelectedItem().toString() : "Poblacion (City Proper)";
                String user = etUser.getText().toString().trim();
                String pass = etPass.getText().toString().trim();

                if (name.isEmpty() || birthday.isEmpty() || ageStr.isEmpty() || contactNo.isEmpty() || address.isEmpty() || user.isEmpty() || pass.isEmpty()) {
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
                uploadProfileAndRegister(capturedProfileBitmap, name, birthday, ageStr, contactNo, address, civilStatus, role, barangayName, user, pass, btnRegister);
            });
        }
    }

    private void uploadProfileAndRegister(Bitmap bitmap, String name, String birthday, String ageStr, String contactNo, String address, String civilStatus, String role, String barangayName, String user, String pass, Button btnRegister) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            bitmap.compress(Bitmap.CompressFormat.JPEG, 95, baos);
            byte[] imageBytes = baos.toByteArray();
            String base64Image = Base64.encodeToString(imageBytes, Base64.DEFAULT);

            ImgBBApi api = ImgBBClient.getClient().create(ImgBBApi.class);
            Call<ImgBBResponse> call = api.uploadImage(ImgBBClient.API_KEY, base64Image);

            call.enqueue(new Callback<>() {
                @Override
                public void onResponse(@NonNull Call<ImgBBResponse> call, @NonNull Response<ImgBBResponse> response) {
                    String photoUrl = "";
                    if (response.isSuccessful() && response.body() != null && response.body().isSuccess() && response.body().getData() != null) {
                        photoUrl = response.body().getData().getUrl();
                    }
                    btnRegister.setText("Creating Account...");
                    registerWithLocalDatabase(name, birthday, ageStr, contactNo, address, civilStatus, role, barangayName, user, pass, photoUrl, btnRegister);
                }

                @Override
                public void onFailure(@NonNull Call<ImgBBResponse> call, @NonNull Throwable t) {
                    btnRegister.setText("Creating Account...");
                    registerWithLocalDatabase(name, birthday, ageStr, contactNo, address, civilStatus, role, barangayName, user, pass, "", btnRegister);
                }
            });
        } catch (Exception e) {
            btnRegister.setText("Creating Account...");
            registerWithLocalDatabase(name, birthday, ageStr, contactNo, address, civilStatus, role, barangayName, user, pass, "", btnRegister);
        }
    }

    private void registerWithLocalDatabase(String name, String birthday, String ageStr, String contactNo, String address, String civilStatus, String role, String barangayName, String user, String pass, String photoUrl, Button btnRegister) {
        long brgyIdTemp = dbHelper.getBarangayIdByName(barangayName);
        if (brgyIdTemp == -1) brgyIdTemp = 1;
        final long barangayId = brgyIdTemp;

        int parsedAge = 0;
        try { parsedAge = Integer.parseInt(ageStr); } catch (Exception ignored) {}
        final int age = parsedAge;

        String empType = "COORDINATOR".equals(role) ? "LGU Employee" : ("WATCHMAN".equals(role) ? "Security Personnel" : "Community Field Worker");

        boolean success = dbHelper.insertUser(name, role, (int) barangayId, birthday, age, contactNo, address, civilStatus, photoUrl, user, pass);
        if (success) {
            // SYNC TO SUPABASE CLOUD API
            User cloudUser = new User(name, empType, role, barangayId, birthday, age, contactNo, address, civilStatus, photoUrl, user, pass);
            ApiClient.getClient().registerUser(cloudUser).enqueue(new Callback<>() {
                @Override
                public void onResponse(@NonNull Call<List<User>> call, @NonNull Response<List<User>> response) {
                    if (response.isSuccessful() && response.body() != null && !response.body().isEmpty()) {
                        User created = response.body().get(0);
                        dbHelper.upsertUserWithId(created.getUserId(), name, role, (int) barangayId, birthday, age, contactNo, address, civilStatus, photoUrl, user, pass);
                    }
                    Toast.makeText(RegisterActivity.this, "Registration Successful & Synced to Cloud!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onFailure(@NonNull Call<List<User>> call, @NonNull Throwable t) {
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
        if (requestCode == CAMERA_PROFILE_CODE && resultCode == RESULT_OK && data != null && data.getExtras() != null) {
            @SuppressWarnings("deprecation")
            Object bitmapObj = data.getExtras().get("data");
            if (bitmapObj instanceof Bitmap) {
                capturedProfileBitmap = (Bitmap) bitmapObj;
                imgProfilePreview.setImageBitmap(capturedProfileBitmap);
            }
        }
    }
}
