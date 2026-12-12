package edu.cpp.cs5800;

import edu.cpp.cs5800.adapter.HttpApiAdapter;
import edu.cpp.cs5800.application.BookingSystem;

public final class Main {
    public static void main(String[] args) throws Exception {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        var server = new HttpApiAdapter(BookingSystem.getInstance()).start(port);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
        System.out.printf("Campus Facility Booking System running at http://127.0.0.1:%d%n",
                server.getAddress().getPort());
    }
}
