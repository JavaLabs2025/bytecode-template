package org.example;

public class Example {

    public static void main(String[] args) {
        MetricsCli.main(args.length == 0 ? new String[]{"src/main/resources/sample.jar"} : args);
    }
}
