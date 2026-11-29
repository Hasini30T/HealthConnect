#!/usr/bin/env bash
# Starts everything in the right order (Linux / macOS / Git-Bash). Needs JDK 25 + Maven + MySQL running.
# Logs go to logs/<service>.log. Stop with: pkill -f spring-boot:run
mkdir -p logs
start() { (cd "$1" && mvn -q spring-boot:run > "../logs/$1.log" 2>&1 &); echo "started $1"; }

start eureka-server;        sleep 20
start patient-service
start doctor-service
start appointment-service
start prescription-service
start payment-service
start video-consultation-service; sleep 20
start api-gateway
echo "Eureka dashboard: http://localhost:8761   |   Gateway: http://localhost:8080"
