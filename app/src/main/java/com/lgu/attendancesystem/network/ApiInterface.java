package com.lgu.attendancesystem.network;

import com.lgu.attendancesystem.model.Attendance;
import java.util.List;
import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Body;

public interface ApiInterface {

    @GET("api/attendance")
    Call<List<Attendance>> getAttendanceLogs();

    @POST("api/attendance")
    Call<Attendance> submitAttendance(@Body Attendance attendance);
    
}
