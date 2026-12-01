package com.lgu.attendancesystem.network;

import com.lgu.attendancesystem.model.User;
import com.lgu.attendancesystem.model.Attendance;
import com.lgu.attendancesystem.model.DtrRecord;
import com.lgu.attendancesystem.model.Memo;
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

    // ATTENDANCE
    @GET("attendance_logs?select=*")
    Call<List<Attendance>> getAttendanceLogs();

    @POST("attendance_logs")
    Call<List<Attendance>> submitAttendance(@Body Attendance attendance);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceStatus(@Query("log_id") String logIdFilter, @Body Map<String, Object> updates);

    // MEMOS
    @GET("memos?select=*")
    Call<List<Memo>> getMemos();

    @POST("memos")
    Call<List<Memo>> submitMemo(@Body Memo memo);

    // DTR
    @GET("dtr_records?select=*")
    Call<List<DtrRecord>> getDtrRecords();

    @POST("dtr_records")
    Call<List<DtrRecord>> submitDtrRecord(@Body DtrRecord dtrRecord);
}
