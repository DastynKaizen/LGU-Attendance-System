# LGU Attendance & Payroll System — End-to-End System Workflow Documentation

---

## 1. Executive Overview & System Architecture

The **LGUAttendanceSystem** for Valencia City LGU is a multi-role Android application designed to track community field worker and watchman attendance using high-accuracy GPS and camera photo proof. The system enforces a **2-Level Verification Hierarchy** before payroll calculation and disbursement, ensuring transparency, auditing, and seamless PDF export of official government forms (Civil Service Form No. 48 DTR and Accomplishment Reports).

---

## 2. User Roles & Access Control Matrix

| Role Code | Role Name | Primary Responsibilities | Main Screens / Components |
| :--- | :--- | :--- | :--- |
| **`CFW_WORKER`** | Community Field Worker | Shift deployment check-in/out, photo proof & GPS location capture, viewing released payslips, exporting DTR & Accomplishment Report PDFs. | `CfwActivity`, `WorkerPayrollActivity` |
| **`WATCHMAN`** | Security Personnel | Shift duty check-in/out with photo & GPS, shift logs tracking, viewing released payslips, exporting official document PDFs. | `WatchmanActivity`, `WorkerPayrollActivity` |
| **`COORDINATOR`** | Barangay Coordinator | **Level 1 Verification**: Monitoring roster and active shift logs for assigned barangay; reviewing and endorsing pending DTR records. | `CoordinatorActivity`, `CoordinatorDtrActivity` |
| **`HRMO_ADMIN`** | HRMO Admin / Command Center | **Level 2 Verification**: City-wide Command Center management, broadcasting memos, reviewing endorsed DTRs, calculating wage/days worked, releasing official payslips. | `DashboardActivity`, `HrmoPayrollActivity` |

---

## 3. Detailed Stage-by-Stage System Workflow

```mermaid
flowchart TD
    subgraph Stage1 ["Stage 1: Authentication & Routing"]
        A[User Input: Username & Password] --> B{Local SQLite Check}
        B -- Found --> C[Load User Session]
        B -- Not Found --> D{Query Supabase API}
        D -- Authenticated --> E[Save User to Local SQLite] --> C
        D -- Failed --> F[Error Toast]
        C --> G[SharedPreferences Session Saved]
        G --> H{Route By Role Code}
        H -- CFW_WORKER --> I[CfwActivity]
        H -- WATCHMAN --> J[WatchmanActivity]
        H -- COORDINATOR --> K[CoordinatorActivity]
        H -- HRMO_ADMIN --> L[DashboardActivity]
    end
```

### Stage 1: Authentication & Session Management
1. **Local Authentication Priority**:
   - `MainActivity` authenticates users against local SQLite table `USERS` joined with `BARANGAYS` via `DatabaseHelper.authenticateUser()`.
2. **Cloud Fallback (Supabase REST Sync)**:
   - If user credentials are not present locally, `ApiClient.getClient().getUserByUsername("eq." + username)` fetches the profile from Supabase Cloud API.
   - If verified, the user is saved locally into SQLite (`insertUser()`).
3. **Session Persistence**:
   - Stores `user_id`, `full_name`, `username`, `role`, `barangay_id`, and `barangay_name` in `SharedPreferences` (`LGU_Session`).

---

### Stage 2: User Profile & Cloud Sync Lifecycle

```mermaid
flowchart TD
    subgraph Stage2 ["Stage 2: Profile & Sync Lifecycle"]
        M[User Registration / Profile Edit] --> N[Capture Profile Photo]
        N --> O[Upload Image to ImgBB API]
        O --> P[Obtain HTTPS Photo URL]
        P --> Q[Save / Update Local SQLite]
        Q --> R[Normalize Birthday YYYY-MM-DD]
        R --> S[Auto-Calculate Age]
        S --> T[Push Profile to Supabase API]
        T --> U[Safe Upsert: Prevent Null / N/A Overwriting]
    end
```

1. **Profile Data Fields**:
   - Full Name, Employee Type, Role Code, Barangay ID, Birthday, Age, Contact Number, Address, Civil Status, Profile Photo Path/URL, Username, Password.
2. **Photo Upload**:
   - Photos captured via camera are compressed, Base64-encoded, and uploaded via `ImgBBApi`. The hosted photo URL is saved in `profile_photo_path`.
3. **Age & Birthday Normalization**:
   - `DatabaseHelper.normalizeBirthday()` standardizes varied input formats (`MM/dd/yyyy`, `MMMM d, yyyy`, etc.) into ISO `yyyy-MM-dd`.
   - `DatabaseHelper.calculateAge()` computes exact years dynamically against current calendar date.
4. **Safe Merging (Null & "N/A" Shielding)**:
   - `upsertUserWithId()` inspects existing non-null database fields in SQLite. If an incoming sync or user edit supplies `null`, empty string, or `"N/A"`, valid existing values are retained.

---

### Stage 3: Shift Attendance & GPS Location Capture

```mermaid
flowchart TD
    subgraph Stage3 ["Stage 3: Shift Attendance & GPS"]
        V[Tap Check-In / Start Deployment] --> W[Capture Photo Proof]
        W --> X[GpsLocationHelper Fix Request]
        X --> Y{Location Quality Filter}
        Y -- Acc <= 100m & Fresh --> Z[Geocoder Reverse Lookup]
        Y -- Stale / Mock / Weak --> AA[Fallback: City/Barangay Format]
        Z --> AB[Sanitize String via cleanLocationString Regex]
        AA --> AB
        AB --> AC[Insert ATTENDANCE Record Status: PENDING]
        AC --> AD[createOrUpdatePendingDtr: DTR_RECORDS = PENDING]
    end
```

1. **Check-In Action**:
   - Worker triggers shift start; app opens high-resolution camera.
2. **GPS Accuracy & Freshness Protocol (`GpsLocationHelper`)**:
   - Concurrently requests updates from `GPS_PROVIDER` and `NETWORK_PROVIDER` with a 3.5-second timeout.
   - Filters mock/emulator locations and stale fixes (> 2 minutes old).
   - If accuracy is > 100 meters, flags location as `"(Signal weak)"`.
   - Reverse-geocodes coordinates into thoroughfare, sublocality (Barangay), and city.
   - Cleans output string using `cleanLocationString` regex to remove raw latitude/longitude digits.
3. **Attendance & DTR Database Insertion**:
   - Creates `ATTENDANCE` entry with `hrmo_approval` = `"PENDING"`.
   - Calls `createOrUpdatePendingDtr()` to initialize/update a `DTR_RECORDS` row with status `"PENDING"`.
4. **End Shift**:
   - Captures time-out photo, updates `time_out` timestamp, and accumulates total hours rendered in the worker's DTR record.

---

### Stage 4: 2-Level Verification, Payroll & Payslip Release

```mermaid
flowchart TD
    subgraph Stage4 ["Stage 4: 2-Level Verification & Payroll"]
        AE[Worker Shift Log] --> AF[DTR_RECORDS Status: PENDING]
        AF --> AG[Level 1: Barangay Coordinator Review]
        AG --> AH[Coordinator Endorses DTR]
        AH --> AI[DTR_RECORDS Status: ENDORSED]
        AI --> AJ[Level 2: HRMO Admin Review]
        AJ --> AK[Confirm Rate: ₱480.00 / day @ ₱60.00/hr]
        AK --> AL[Compute: Days Worked = totalHours / 8.0]
        AL --> AM[Compute: Gross Pay = Days Worked * Rate]
        AM --> AN[Execute Atomic SQLite Transaction]
        AN --> AO[DTR_RECORDS Status ──> APPROVED]
        AN --> AP[PAYROLL Row Inserted ──> Status: RELEASED]
    end
```

1. **Level 1 Verification (Barangay Coordinator)**:
   - **Screen**: `CoordinatorDtrActivity`
   - **Action**: Coordinator reviews logs for workers belonging to their assigned `barangay_id` and endorses them.
   - **Database Update**: Sets `DTR_RECORDS.status` = `"ENDORSED"` and logs `endorsed_by_coordinator_id`.
2. **Level 2 Verification & Payroll Release (HRMO Admin)**:
   - **Screen**: `HrmoPayrollActivity`
   - **Action**: HRMO Admin reviews endorsed DTRs across all barangays.
   - **Computation Formulas**:
     - Daily Rate: **₱480.00 / day** (₱60.00 / hour for an 8-hour shift).
     - $\text{Days Worked} = \frac{\text{Total Hours Rendered}}{8.0}$
     - $\text{Gross Salary} = \text{Days Worked} \times \text{Rate Per Day}$
   - **Atomic Transaction (`approveDtrAndGeneratePayroll`)**:
     1. Updates `DTR_RECORDS.status` to `"APPROVED"` and stores `approved_by_hrmo_id`.
     2. Inserts entry into `PAYROLL` table with calculated gross pay, `disbursement_status` = `"RELEASED"`, and timestamp (`disbursed_at`).

---

### Stage 5: Worker Payslip View & Official PDF Export

```mermaid
flowchart TD
    subgraph Stage5 ["Stage 5: Payslip & PDF Export"]
        AQ[Worker Opens WorkerPayrollActivity] --> AR[Render Official Released Payslip Card]
        AR --> AS[View Verification Trail: Level 1 & Level 2 Sign-Offs]
        AS --> AT{Export Document}
        AT -- CS Form 48 --> AU[DtrPdfGenerator.generateForm48Pdf]
        AT -- Accomplishment --> AV[DtrPdfGenerator.generateAccomplishmentReportPdf]
        AU --> AW[Format A4 31-Day Grid & Undertime]
        AV --> AX[Format Task & Location Breakdown]
        AW --> AY[Android FileProvider Share / Print Intent]
        AX --> AY
    end
```

1. **Payslip Display (`WorkerPayrollActivity`)**:
   - Queries `PAYROLL` joined with `DTR_RECORDS`, `USERS`, and `BARANGAYS`.
   - Displays gross amount, cutoff dates, days worked, daily rate, and full approval trail (Coordinator & HRMO Admin names + timestamp).
2. **Official PDF Exports (`DtrPdfGenerator`)**:
   - **Civil Service Form No. 48 (DTR PDF)**: Standard A4 document containing 31-day table grid (A.M./P.M. Arrival & Departure), undertime hours/minutes, official headers, and worker/supervisor signature blocks.
   - **Accomplishment Report PDF**: Summarizes duty types, total rendered hours, locations, and approval timestamps.
3. **Sharing & Printing**:
   - Employs Android `FileProvider` (`com.lgu.attendancesystem.fileprovider`) to securely launch `Intent.ACTION_SEND` for external PDF viewers, email, or wireless printing.

---

## 4. Status Transition Summary Table

| Entity | Initial Status | Action / Event | Actor | Resulting Status |
| :--- | :--- | :--- | :--- | :--- |
| **Attendance Log** | `PENDING` | Shift Check-in / Out completed | CFW Worker / Watchman | `Pending Coordinator` |
| **Attendance Log** | `Pending Coordinator` | Coordinator verifies shift log | Coordinator | `Approved` |
| **DTR Record** | *(Created)* | Shift hours logged | Database System | `PENDING` |
| **DTR Record** | `PENDING` | Coordinator endorses DTR | Coordinator | `ENDORSED` |
| **DTR Record** | `ENDORSED` | HRMO Admin approves DTR | HRMO Admin | `APPROVED` |
| **Payroll Record** | *(Created)* | HRMO Admin generates payroll | HRMO Admin | `RELEASED` |

---

## 5. Database Entity Relationship Diagram (ERD)

```mermaid
erDiagram
    USERS ||--o{ ATTENDANCE : "logs"
    USERS ||--o{ DTR_RECORDS : "renders"
    BARANGAYS ||--o{ USERS : "belongs to"
    DTR_RECORDS ||--|| PAYROLL : "generates"
    USERS ||--o{ DTR_RECORDS : "endorses (Coordinator)"
    USERS ||--o{ DTR_RECORDS : "approves (HRMO)"

    USERS {
        long user_id PK
        string full_name
        string role_code
        long barangay_id FK
        string birthday
        int age
        string contact_number
        string address
        string civil_status
        string profile_photo_path
        string username
        string password_hash
    }

    ATTENDANCE {
        long log_id PK
        long user_id FK
        string time_in
        string time_out
        string shift_type
        string gps_location
        string photo_path
        string hrmo_approval
    }

    DTR_RECORDS {
        long dtr_id PK
        long user_id FK
        string period_start
        string period_end
        double total_hours_rendered
        string status
        long endorsed_by_coordinator_id FK
        long approved_by_hrmo_id FK
    }

    PAYROLL {
        long payroll_id PK
        long dtr_id FK
        long user_id FK
        double rate_per_day
        double days_worked
        double gross_amount
        string disbursement_status
        string disbursed_at
    }
```
