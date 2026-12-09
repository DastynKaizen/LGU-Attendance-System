package com.lgu.attendancesystem.network;

import com.lgu.attendancesystem.model.User;
import com.lgu.attendancesystem.model.Attendance;
import com.lgu.attendancesystem.model.DtrRecord;
import com.lgu.attendancesystem.model.Payroll;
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

    @PATCH("users")
    Call<List<User>> updateUser(@Query("user_id") String userIdFilter, @Body User user);

    // ATTENDANCE LOGS
    @GET("attendance_logs?select=*")
    Call<List<Attendance>> getAttendanceLogs();

    @POST("attendance_logs")
    Call<List<Attendance>> submitAttendance(@Body Attendance attendance);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceStatus(@Query("log_id") String logIdFilter, @Body Map<String, Object> updates);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceLogById(@Query("id") String idFilter, @Body Map<String, Object> updates);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceByTimeOut(@Query("user_id") String userIdFilter, @Query("time_out") String timeOutFilter, @Body Map<String, Object> updates);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceByTimeIn(@Query("user_id") String userIdFilter, @Query("time_in") String timeInFilter, @Body Map<String, Object> updates);

    @PATCH("attendance_logs")
    Call<List<Attendance>> updateAttendanceLog(@Query("log_id") String logIdFilter, @Body Map<String, Object> updates);

    // DTR RECORDS
    @GET("dtr_records?select=*")
    Call<List<DtrRecord>> getAllDtrRecords();

    @GET("dtr_records?select=*")
    Call<List<DtrRecord>> getDtrRecordsByUser(@Query("user_id") String userIdFilter);

    @POST("dtr_records")
    Call<List<DtrRecord>> submitDtrRecord(@Body DtrRecord record);

    @PATCH("dtr_records")
    Call<List<DtrRecord>> updateDtrRecord(@Query("dtr_id") String dtrIdFilter, @Body Map<String, Object> updates);

    // PAYROLL
    @GET("payroll?select=*")
    Call<List<Payroll>> getAllPayrollRecords();

    @GET("payroll?select=*")
    Call<List<Payroll>> getPayrollByUser(@Query("user_id") String userIdFilter);

    @POST("payroll")
    Call<List<Payroll>> submitPayroll(@Body Payroll payroll);

    @PATCH("payroll")
    Call<List<Payroll>> updatePayroll(@Query("payroll_id") String payrollIdFilter, @Body Map<String, Object> updates);

    // MEMOS
    @GET("memos?select=*")
    Call<List<Memo>> getAllMemos();

    @POST("memos")
    Call<List<Memo>> submitMemo(@Body Memo memo);
}
