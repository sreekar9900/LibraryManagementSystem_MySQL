# How to Run - Library Management System

Works on Windows 10 and Windows 11 (also macOS / Linux with the same commands).

## 1. What you need

| Requirement | Details |
|-------------|---------|
| Java JDK | **Version 11 or newer**. JDK 17 or 21 is recommended. (JDK, not just JRE - you need `javac`.) |
| VS Code | Latest version |
| VS Code extension | **Extension Pack for Java** (publisher: Microsoft). It includes Language Support for Java, Debugger for Java and Project Manager for Java. |

### Check that Java is installed

Open **Command Prompt** or PowerShell and type:

```
java -version
javac -version
```

Both commands must print a version number (11 or higher). If `javac` is "not recognized", install a JDK
(for example Eclipse Temurin / Adoptium JDK 21 from adoptium.net), tick the option **"Set JAVA_HOME"** /
**"Add to PATH"** during installation, and then close and reopen VS Code.

### Install the VS Code extension

1. Open VS Code.
2. Press **Ctrl + Shift + X** (Extensions).
3. Search for **Extension Pack for Java** and click **Install**.

## 2. Open the project

1. In VS Code choose **File > Open Folder...**
2. Select the **LibraryManagementSystem** folder (the one that contains `src`, `data` and `README.md`)
   and click **Select Folder**.
3. If VS Code asks "Do you trust the authors?", click **Yes, I trust the authors**.

> Open the folder itself, not a parent folder, otherwise the program will not find the `data` folder.

## 3. Compile and run (recommended: terminal)

1. In VS Code open the terminal: **Terminal > New Terminal** (shortcut **Ctrl + `**).
   Make sure the prompt is inside the `LibraryManagementSystem` folder.
2. Compile:

   ```
   javac -d bin src/*.java
   ```

   No output means success. A `bin` folder with `.class` files is created.

3. Run:

   ```
   java -cp bin LibraryManagementSystem
   ```

4. Use the menu by typing a number and pressing **Enter**. Choose **7** in the main menu to exit.

### Shortcut on Windows

Double-click **`run.bat`** in the project folder. It compiles and runs the program in one step.

### Alternative: Run button in VS Code

Open `src/LibraryManagementSystem.java` and click **Run** above the `main` method (or press **F5**).
The included `.vscode` settings make the program run in the integrated terminal, where you can type.
If you cannot type input, use the terminal commands above instead.

## 4. Try it with demo data (optional)

The `sample_data` folder contains 8 books and 4 students.

Windows (Command Prompt):

```
copy sample_data\*.csv data\
```

Windows (PowerShell) or macOS/Linux:

```
cp sample_data/*.csv data/
```

Start the program again to see the demo records. To start from an empty library again, delete the three
files inside `data` - the program recreates them automatically.

## 5. Where is my data saved?

In the `data` folder (`books.csv`, `students.csv`, `issue_records.csv`, and `settings.properties` once you
change the fine settings). Data is saved after every change, so you can close the window at any time.

## 6. Run the tests (optional)

```
javac -d bin src/*.java
javac -cp bin -d bin test/LibraryTest.java
java -cp bin LibraryTest
```

Expected last line: `Result: 61 passed, 0 failed.`

Run a scripted console scenario against a separate test folder (so your real data is untouched):

macOS / Linux / Git Bash:

```
java -cp bin LibraryManagementSystem testdata < test/scenario1_main_flow.txt
```

PowerShell:

```
Get-Content test\scenario1_main_flow.txt | java -cp bin LibraryManagementSystem testdata
```

## 7. Troubleshooting

| Problem | Solution |
|---------|----------|
| `'javac' is not recognized` | A JDK is not installed or not on PATH. Install a JDK (see section 1), then reopen VS Code / the terminal. |
| `'java' is not recognized` | Same as above. |
| `Could not find or load main class LibraryManagementSystem` | You are not in the project folder, or the code is not compiled. Run `javac -d bin src/*.java` first, and use `-cp bin` exactly as shown. |
| `error: file not found: src/*.java` | The terminal is in the wrong folder. Use `cd` to go to the `LibraryManagementSystem` folder. |
| `UnsupportedClassVersionError` | The JDK used to run is older than the one used to compile. Delete the `bin` folder and compile again with the same JDK. |
| Program starts but shows no books / students | You started it from a different folder, so it used a different `data` folder. Start it from the project root. |
| Cannot type input when using the Run button | Use the terminal commands in section 3, or check that `.vscode/settings.json` is present. |
| `[WARNING] ... skipped` when the program starts | A line in a data file was damaged. Valid data is still loaded and a backup copy `*.bak-<number>` of the file was saved in `data`. |
| Strange characters in the console on Windows | The program prints only plain ASCII characters, so this should not happen. Make sure you are using the Command Prompt, PowerShell or the VS Code terminal. |
| Java extension shows red errors but `javac` works | Press **Ctrl + Shift + P**, run **Java: Clean Java Language Server Workspace**, then restart VS Code. |


## MySQL storage (optional)

The program can store its data in MySQL instead of the CSV files. See section 14 of README.md for the
one-time setup (create the database with `database/schema.sql`, put the MySQL Connector/J jar in `lib`,
edit `db.properties`). To keep using the CSV files, start with `run_gui.bat --csv` or `run.bat --csv`.
