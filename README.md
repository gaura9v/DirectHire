# Simple Java Web Job Portal

A beginner-friendly web application for posting, viewing, updating, and deleting job listings.

## Preview

![Job Portal preview](screenshots/job-portal-preview.png)

## Features

- Post job listings with a title, company, location, and description.
- Browse all available listings.
- Edit or delete existing listings.
- Use the REST API at `/api/jobs`.

## Tech stack

- Java
- Built-in Java HTTP Server
- HTML, CSS, and JavaScript

## Requirements

- Java Development Kit (JDK) 8 or later

## Run the application

From the project folder, run this simple command:

```sh
./run.sh
```

Open [http://localhost:8080](http://localhost:8080) in your browser. The page lets you create, edit, and delete job listings.

You can also start the **Run Job Portal Web App** task in VS Code.

Job listings are stored in memory, so they are cleared when the server stops.
