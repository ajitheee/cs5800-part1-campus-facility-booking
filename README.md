# Campus Facility Booking System · Part 1

This CS5800 monolith gives campus users a shared schedule for a study room, gym court, and computer lab. A single JVM serves a loopback HTTP API, applies booking rules, stores bookings, and records audit and simulated notification entries. The facility catalog is seeded at startup. Bookings and event entries are held in memory and reset on restart. The API accepts a caller-provided user ID for attribution and the local demo has no login.

## Build, test, and run

Use JDK 21 through 24 with the included Gradle wrapper. The build emits Java 21 bytecode. The first build may download Gradle and dependencies.

| Action | Windows PowerShell | macOS or Linux |
|---|---|---|
| Compile, test, and assemble | `.\gradlew.bat clean build` | `./gradlew clean build` |
| Run tests only | `.\gradlew.bat test` | `./gradlew test` |
| Run HTTP server | `.\gradlew.bat run` | `./gradlew run` |
| Choose another port | `.\gradlew.bat run --args=8081` | `./gradlew run --args=8081` |

In IntelliJ IDEA, open this folder as a Gradle project and use an installed JDK from the supported range as the Gradle JVM. Run `edu.cpp.cs5800.Main` or the Gradle `application > run` task. Use the Gradle test task or run either JUnit class from the editor. The test report is generated at `build/reports/tests/test/index.html`.

`build` produces an application distribution under `build/distributions`. Extract either archive and run the launcher in its `bin` folder with a compatible Java runtime. The application and its JSON library run in one process.

## Requirements and use cases

| Use case | Request | Expected behavior |
|---|---|---|
| Check the service | `GET /health` | Returns `200` with status `UP`. |
| Browse rooms | `GET /facilities` | Lists facility IDs, names, types, and capacities. |
| Reserve a room | `POST /bookings` | Creates a confirmed booking and returns its ID with `201`. |
| Review the schedule | `GET /bookings` | Lists confirmed and cancelled bookings with their status. |
| Cancel a reservation | `DELETE /bookings/{id}` | Returns the cancelled booking with `200` and releases its slot. |
| Track booking changes | Create or cancel | Successful changes produce one audit entry and one simulated notification. |

A reservation requires an existing facility, a nonblank user ID and purpose, and ISO local timestamps on the same date. Start must precede end, and both must be within 08:00–22:00. Time intervals include their start and exclude their end, so adjacent reservations are permitted. A room conflict, a daily limit violation, or a second cancellation returns `409`. Unknown facility and booking IDs return `404`. Malformed or out-of-policy requests return `400`. Send booking bodies as `application/json` and keep them within 16 KiB.

Each student can reserve up to three total hours in the Library Study Room per campus date. The gym and computer lab have no daily duration cap. The library form offers durations within the student's remaining time and the room's closing time. The system adds up confirmed library bookings and matches user IDs without regard to case or surrounding whitespace. Cancelling a library booking returns that time to the student's daily allowance.

### Browser demonstration

With the application running, open http://127.0.0.1:8080/ to browse the catalog, reserve a room, and cancel bookings.

### Local demonstration in PowerShell

With the application running, use a second terminal.

```powershell
$base = 'http://127.0.0.1:8080'
Invoke-RestMethod "$base/facilities"
$body = @{
    facilityId = 'LIB-101'
    userId = 'student-100'
    start = '2030-04-10T10:00'
    end = '2030-04-10T11:00'
    purpose = 'Study group'
} | ConvertTo-Json
$booking = Invoke-RestMethod "$base/bookings" -Method Post -ContentType 'application/json' -Body $body
$booking
Invoke-RestMethod "$base/bookings"
Invoke-RestMethod "$base/bookings/$($booking.id)" -Method Delete
```

## Design patterns

| Pattern | Code | Reason |
|---|---|---|
| Singleton | `BookingSystem.Holder`, used by `Main` | Publishes one production application instance with JVM-managed initialization. Tests create isolated instances. |
| Facade | `BookingSystem` | Gives the HTTP layer a small API for listing, creating, and cancelling without exposing storage or events. |
| Builder | `Booking.Builder` | Names the input fields and builds a validated, immutable reservation. |
| Strategy | `AvailabilityStrategy` and `BusinessHoursStrategy` | Keeps time and conflict rules out of the creation command. |
| Command | `BookingCommand`, `CreateBookingCommand`, `CancelBookingCommand` | Encapsulates each mutation and gives both operations a common execution boundary. |
| Observer | `BookingEventPublisher`, `BookingObserver`, `AuditLogObserver`, `EmailNotificationAdapter` | Sends successful mutations to independent audit and simulated notification subscribers. |
| Repository | `FacilityRepository`, `BookingRepository`, `InMemoryRepositories` | Keeps booking logic independent of the data structure used for lookups and writes. |
| Adapter | `HttpApiAdapter` | Translates HTTP paths, methods, and JSON into application calls and maps the results back to HTTP responses. |
| Simple Factory | `FacilityFactory.create` | Centralizes facility creation and normalizes facility types at the catalog boundary. |

## UML class diagram

```mermaid
classDiagram
    HttpApiAdapter --> BookingSystem
    BookingSystem --> BookingCommand
    BookingSystem --> FacilityFactory
    BookingSystem --> BookingEventPublisher
    BookingCommand <|.. CreateBookingCommand
    BookingCommand <|.. CancelBookingCommand
    CreateBookingCommand --> FacilityRepository
    CreateBookingCommand --> AvailabilityStrategy
    CreateBookingCommand --> BookingRepository
    CancelBookingCommand --> BookingRepository
    AvailabilityStrategy <|.. BusinessHoursStrategy
    BookingRepository --> Booking
    FacilityRepository --> Facility
    FacilityFactory --> Facility
    BookingEventPublisher --> BookingObserver
    BookingObserver <|.. AuditLogObserver
    BookingObserver <|.. EmailNotificationAdapter
```

## UML sequence diagram for creating a booking

```mermaid
sequenceDiagram
    actor Student
    participant HTTP as HttpApiAdapter
    participant Facade as BookingSystem
    participant Create as CreateBookingCommand
    participant Policy as BusinessHoursStrategy
    participant Store as BookingRepository
    participant Events as BookingEventPublisher

    Student->>HTTP: POST /bookings
    HTTP->>Facade: createBooking(fields)
    Facade->>Facade: Build validated Booking
    Facade->>Create: Execute command under mutation lock
    Create->>Create: Look up facility
    Create->>Store: Read schedule
    Create->>Policy: Check hours and overlap
    alt request is available
        Create->>Store: Save confirmed booking
        Create->>Events: Publish CREATED
        Events->>Events: Notify audit and notification observers
        Create-->>Facade: Booking
        Facade-->>HTTP: Booking
        HTTP-->>Student: 201 JSON
    else overlapping confirmed booking
        Create-->>HTTP: Conflict through facade
        HTTP-->>Student: 409 JSON error
    end
```

## Refactoring from the supplied starter

| Before | After | Benefit |
|---|---|---|
| Gradle required an absent JDK 21 toolchain and the test files only had standalone entry points. | The build uses the installed JDK with Java 21 release output and discovers JUnit tests. | One build command verifies both suites and assembles the distribution. |
| The HTTP controller matched path prefixes, parsed JSON via regex, and returned `400` for all application failures. | Exact route and method handling, strict Gson parsing, and status mapping live in the HTTP adapter. | Malformed requests cannot be mistaken for valid bookings, and clients can distinguish validation, conflicts, and missing resources. |
| Creation checked then saved in separate operations, and cancellation mutated a shared object. | The facade serializes commands and cancellation saves a replacement booking value. | Concurrent callers cannot double-book a slot, and earlier booking snapshots remain stable. |
| Closing-time checks compared whole hours. | The policy compares full local times. | A booking ending at 22:00 is accepted, while one ending at 22:01 is rejected. |

For cancellation, the adapter extracts the booking ID and calls the facade. The cancellation command loads the reservation, creates the cancelled value, and saves it before publishing the event. The HTTP adapter serializes that result using the same response mapping as creation and listing.

## Development process and AI assistance

I directed the project requirements and reviewed the browser demos. I refined the reservation policy so the three-hour daily limit applies only to the Library Study Room, and asked for the form to offer durations within the student's remaining allowance. AI helped implement and debug the Java application, browser interface, tests, and documentation.

Examples of my development requests, paraphrased:

- Build and run the campus booking monolith with at least seven design patterns, unit tests, and acceptance tests.
- Check every booking control, stress-test simultaneous requests, and investigate overlapping date fields at smaller screen widths.
- Apply the three-hour daily cap only to the library study room and limit the duration options before submission.

## Part 1 recording outline

- **0:00–1:00** Introduce the campus scheduling problem, catalog, and one-process architecture.
- **1:00–3:00** Show all three facilities. Reserve two hours in the Library Study Room with a fresh demo student ID. Pick a later free start time on the same date to show that the Duration menu now offers at most one hour. Book that hour and show that the library form disables further bookings that day. Cancel one library booking and show the duration options return.
- **3:00–4:00** Book the gym for more than three hours and use another demo student ID to attempt the same gym slot. Show the conflict, then cancel the first booking to release the slot.
- **4:00–7:00** Follow a booking from `HttpApiAdapter` to the `BookingSystem` facade and through `CreateBookingCommand`, the business-hours strategy, the library limit, the repository, and the observers. Point out the builder, singleton, and facility factory using the pattern table.
- **7:00–8:30** Show the Gradle test report. Explain how strict request parsing, immutable cancellation, and the mutation lock address starter defects.
