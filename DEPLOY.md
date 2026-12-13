# DataShelf - deploy guide (beginner level)

This guide puts DataShelf on any host that can run a Java jar or a Docker image.
It does not depend on one company: the same steps work on any host that gives you
a public URL, a MySQL database and a way to set environment variables.

---

## 1. What the host must provide

- A Java 17 runtime **or** Docker. (The Dockerfile is in the project root.)
- A MySQL 8 database (most hosts offer one as a free add-on).
- A way to set environment variables (a settings page or a config file).
- A writable disk folder for uploaded files. On many free hosts the normal disk is
  temporary, so attach a small persistent volume and point `DATASHELF_UPLOAD_DIR`
  at it. Without it, uploaded CSV files disappear when the app restarts.

## 2. Environment variables (exact list)

| Variable | Required | Default if missing | What it is |
|---|---|---|---|
| `DB_URL` | yes in the cloud | `jdbc:mysql://localhost:3306/datashelf?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8` | Full JDBC URL of your MySQL database |
| `DB_USER` | yes in the cloud | `datashelf` | Database user |
| `DB_PASS` | yes in the cloud | `datashelf` | Database password |
| `PORT` | usually set by the host | `8080` | HTTP port. If `PORT` is not set, `DATASHELF_PORT` is used. |
| `DATASHELF_UPLOAD_DIR` | recommended | `uploads` | Folder for uploaded and seeded CSV files. Must be writable. |
| `SERVER_ADDRESS` | no | `0.0.0.0` | Address the app binds to. Keep the default on a host. |

How to build `DB_URL` from the values your host shows:

```
jdbc:mysql://HOST:PORT/DATABASE_NAME?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8
```

Use port `3306` unless the host shows a different one. Put the real database name
in place of `DATABASE_NAME`. Keep the `?` part as it is.

## 3. Make the database

Run these statements in the host's MySQL console (or in MySQL Workbench connected
to the cloud database). Use your own password:

```sql
CREATE DATABASE datashelf CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'datashelf'@'%' IDENTIFIED BY 'change-this-password';
GRANT ALL PRIVILEGES ON datashelf.* TO 'datashelf'@'%';
FLUSH PRIVILEGES;
```

Notes:
- Use `'%'` instead of `'localhost'`, because the app connects from another machine.
- Many hosts create the database and user for you. In that case skip this step and
  copy the host, port, database name, user and password into the variables above.
- You do not need to create tables. The app creates them on its first start.

## 4. Build the jar

On your PC, in the project folder:

```bash
./mvnw clean package
```

This runs the 30 unit tests and writes `target/datashelf-1.0.0.jar`.
The Maven wrapper downloads Maven itself, so a local Maven install is not needed.

## 5. Start the app

### Option A - jar

```bash
java -jar target/datashelf-1.0.0.jar
```

### Option B - Docker (uses the Dockerfile)

The Dockerfile builds the jar itself in a first stage, so step 4 is not needed for
this option. You do not need Maven or Java on your PC.

```bash
docker build -t datashelf .
docker run -p 8080:8080 --env-file .env datashelf
```

Put the variables from step 2 in a local `.env` file for this command.
Do not commit that file. Do not put `PORT` in that file on your PC unless you
want another port: the image does not fix a port, the host gives it.

On Render: choose **Docker** as the environment, leave the Dockerfile path as
`./Dockerfile`, and set `DB_URL`, `DB_USER`, `DB_PASS` and `DATASHELF_UPLOAD_DIR`
as environment variables. Do not set `PORT`: Render sets it and the app reads it.
Add a disk at `/app/uploads` so uploaded files survive a restart.

## 6. What happens on the first start

1. The app reads `schema.sql` and creates the eleven tables if they are missing.
   This is safe on every restart.
2. If the `users` table is empty, it reads `sample-data.sql` and loads the demo data:
   five accounts, eight categories, eighteen tags and twenty-four datasets.
3. For every sample dataset it copies the CSV from `sample-datasets/` into
   `DATASHELF_UPLOAD_DIR` and profiles it with the real profiling engine. The numbers
   on the site come from that run, not from fixed text.
4. The second start sees five users and skips the sample data.

Important: the folder `sample-datasets/` must be next to the jar (or inside the
Docker image, which the Dockerfile does). If it is missing, the demo datasets stay
empty and the log shows a warning.

## 7. Check it

Open the public URL of the app, for example `https://your-app.example.com`.
Log in with:

| Username | Password | Role |
|---|---|---|
| `admin` | `Admin@123` | admin |
| `asha` | `Member@123` | member |

Then open the home page, one dataset page and the admin analytics page.

## 8. Before you share the link on a resume

- The demo logins above are public and fixed. Anyone can log in as `admin`.
  For a public link, change the seeded passwords in `sample-data.sql` before the
  first start, or keep the site read-only for visitors.
- A free host may sleep the app when nobody uses it. The first visit is then slow.
- The free MySQL plan may have a small size limit. The app needs about 2 MB for the
  demo data.
- If uploads stop working after a redeploy, the upload folder is not persistent.
  Mount a volume and set `DATASHELF_UPLOAD_DIR` to it.

## 9. Common errors

| Error | Likely cause | Fix |
|---|---|---|
| `Communications link failure` | Wrong `DB_URL`, or the database is not reachable | Check host, port and that the host allows outside connections |
| `Access denied for user` | Wrong `DB_USER` / `DB_PASS`, or the user has no rights from another machine | Recreate the user with `'%'` host and grant rights again |
| `Unknown database 'datashelf'` | The database was not created | Run step 3 |
| App starts but the port is wrong | The host sets `PORT` and the app ignored it | This project reads `PORT`; check the host's port setting |
| Datasets shown but downloads fail | Upload folder changed or was wiped | Use one persistent `DATASHELF_UPLOAD_DIR` |
