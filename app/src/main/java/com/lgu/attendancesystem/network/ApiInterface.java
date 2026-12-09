package com.lgu.attendancesystem.network;

import com.lgu.attendancesystem.model.User;
import com.lgu.attendancesystem.model.Attendance;
import java.util.List;
import java.util.Map;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.PATCH;
import retrofit2.http.Body;
import retrofit2.http.Query;

public interface ApiInterface {

    // USERS
    @GET("users?select=*")
    Call<List<User>> getAllUsers();

    @GET("users?select=*")
    Call<List<User>> getUserByUsername(@Query("username") String usernameFilter);

    @GET("users?select=*")
    Call<List<User>> getUsersByBarangay(@Query("barangay_id") String barangayFilter);

    @POST("users")
    Call<List<User>> registerUser(@Body User user);

    @PATCH("users")
    Call<List<User>> updateUser(@Query("user_id") String userIdFilter, @Body User user);

    // ATTENDANCE
    @GET("attendance_logs?select=*")
    Call<List<Attendance>> getAttendanceLogs();

    @POST("attendance_logs")
    Call<List<Attendance>> submitAttendance(@Body Attendance attendance);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceStatus(@Query("log_id") String logIdFilter, @Body Map<String, Object> updates);
}
