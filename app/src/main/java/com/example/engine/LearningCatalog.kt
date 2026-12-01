package com.example.engine

data class LearningTopic(
    val id: String,
    val languageId: String,
    val title: String,
    val level: String,
    val summary: String,
    val explanation: String,
    val exampleCode: String,
    val fileName: String
)

data class CodingChallenge(
    val id: String,
    val languageId: String,
    val title: String,
    val difficulty: String,
    val prompt: String,
    val starterCode: String,
    val expectedSubstring: String
)

data class ProjectTemplateSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val languageId: String
)

object LearningCatalog {

    val templates: List<ProjectTemplateSpec> = listOf(
        ProjectTemplateSpec("html_starter", "HTML5 Modern Starter", "Responsive HTML, CSS & JS boilerplate", "html"),
        ProjectTemplateSpec("login_dashboard", "Auth + Dashboard Web App", "Login screen & responsive analytics dashboard", "html"),
        ProjectTemplateSpec("react_cdn", "React 18 Interactive App", "JSX components with Babel & Hooks", "react"),
        ProjectTemplateSpec("node_api", "Node.js API Handler", "package.json + server request handler", "nodejs"),
        ProjectTemplateSpec("python_cli", "Python CLI Starter", "Typed functions & loop utilities", "python"),
        ProjectTemplateSpec("java_app", "Java Console App", "Object-oriented Main.java entry", "java"),
        ProjectTemplateSpec("cpp_app", "C++ STL Starter", "Vectors & fast I/O template", "cpp"),
        ProjectTemplateSpec("sql_lab", "SQLite Database Lab", "Schema, seed inserts & queries", "sql")
    )

    val topics: List<LearningTopic> = listOf(
        LearningTopic(
            id = "html_flex_grid",
            languageId = "html",
            title = "Responsive Flexbox & Grid Layout",
            level = "Beginner",
            summary = "Build mobile-first cards that adapt seamlessly to desktop viewports.",
            explanation = "CSS Grid (`display: grid`) with `repeat(auto-fit, minmax(180px, 1fr))` automatically wraps columns across mobile and landscape screens without media queries.",
            exampleCode = """<!DOCTYPE html>
<html>
<head>
  <style>
    body { background: #0b1220; color: #f1f5f9; font-family: system-ui; padding: 16px; }
    .grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 12px; }
    .card { background: #151f32; border: 1px solid #2589ff44; padding: 16px; border-radius: 12px; }
  </style>
</head>
<body>
  <div class="grid">
    <div class="card">Card 1</div>
    <div class="card">Card 2</div>
    <div class="card">Card 3</div>
  </div>
</body>
</html>""",
            fileName = "flex_grid_example.html"
        ),
        LearningTopic(
            id = "js_async_fetch",
            languageId = "javascript",
            title = "Async/Await & Array Pipelines",
            level = "Intermediate",
            summary = "Transform collections cleanly with map, filter, reduce, and async functions.",
            explanation = "Modern JavaScript uses `map`, `filter`, and `reduce` for declarative data pipelines, and `async/await` for readable asynchronous workflows.",
            exampleCode = """const projects = [
  { name: "Vikku Web", stars: 48, active: true },
  { name: "Legacy Tool", stars: 12, active: false },
  { name: "AI Helper", stars: 95, active: true }
];

const topActive = projects
  .filter(p => p.active)
  .sort((a, b) => b.stars - a.stars)
  .map(p => p.name + " (" + p.stars + "*)");

console.log("Top Active:", topActive.join(", "));""",
            fileName = "array_pipeline.js"
        ),
        LearningTopic(
            id = "sql_joins_agg",
            languageId = "sql",
            title = "SQLite Joins & Aggregations",
            level = "Intermediate",
            summary = "Group rows with COUNT, SUM, and ORDER BY in local SQLite.",
            explanation = "SQLite executes `GROUP BY` aggregations directly inside Vikku Code. Pair `CREATE TABLE`, `INSERT`, and `SELECT` to verify schema design.",
            exampleCode = """CREATE TABLE orders (id INTEGER PRIMARY KEY, category TEXT, amount REAL);
INSERT INTO orders (category, amount) VALUES
  ('IDE', 49.0), ('Cloud', 120.0), ('IDE', 35.0), ('AI', 85.0);

SELECT category, COUNT(*) AS total_orders, SUM(amount) AS revenue
FROM orders
GROUP BY category
ORDER BY revenue DESC;""",
            fileName = "aggregations.sql"
        ),
        LearningTopic(
            id = "py_comprehensions",
            languageId = "python",
            title = "Python List Comprehensions & Dicts",
            level = "Beginner",
            summary = "Write concise Pythonic transformations and frequency maps.",
            explanation = "List comprehensions combine iteration and filtering in one readable expression: `[x * x for x in nums if x % 2 == 0]`.",
            exampleCode = """nums = [1, 2, 3, 4, 5, 6]
even_squares = [n * n for n in nums if n % 2 == 0]
print("Even squares:", even_squares)""",
            fileName = "comprehensions.py"
        ),
        LearningTopic(
            id = "java_streams",
            languageId = "java",
            title = "Java Collections & Streams",
            level = "Intermediate",
            summary = "Process strongly typed lists with Java Stream API.",
            explanation = "Java 8+ Streams let you filter, map, and collect lists cleanly without mutable temporary loops.",
            exampleCode = """import java.util.*;
public class Main {
    public static void main(String[] args) {
        List<String> langs = List.of("Kotlin", "Java", "Python", "C++");
        langs.stream()
             .filter(l -> l.length() >= 4)
             .map(String::toUpperCase)
             .forEach(System.out::println);
    }
}""",
            fileName = "StreamsDemo.java"
        ),
        LearningTopic(
            id = "cpp_vectors",
            languageId = "cpp",
            title = "C++ Vectors & Range Loops",
            level = "Beginner",
            summary = "Use std::vector and std::sort safely in modern C++.",
            explanation = "`std::vector` provides dynamic contiguous arrays with RAII memory management.",
            exampleCode = """#include <iostream>
#include <vector>
#include <algorithm>
using namespace std;

int main() {
    vector<int> scores = {42, 98, 73, 85};
    sort(scores.begin(), scores.end());
    for (int s : scores) cout << s << " ";
    return 0;
}""",
            fileName = "vectors.cpp"
        )
    )

    val challenges: List<CodingChallenge> = listOf(
        CodingChallenge(
            id = "js_palindrome",
            languageId = "javascript",
            title = "Sum of Even Numbers",
            difficulty = "Easy",
            prompt = "Write JavaScript that computes the sum of all even numbers from [1, 2, 3, 4, 5, 6, 7, 8] and logs `20` via console.log().",
            starterCode = """const nums = [1, 2, 3, 4, 5, 6, 7, 8];
// Compute sum of even numbers and print it with console.log
let sum = 0;
for (const n of nums) {
  if (n % 2 === 0) sum += n;
}
console.log(sum);""",
            expectedSubstring = "20"
        ),
        CodingChallenge(
            id = "sql_top_scorer",
            languageId = "sql",
            title = "Top Scoring Student Query",
            difficulty = "Easy",
            prompt = "Create a `students(name TEXT, score INTEGER)` table, insert at least 2 rows including `('Vikku', 99)`, and SELECT the highest scorer's name.",
            starterCode = """CREATE TABLE students (name TEXT, score INTEGER);
INSERT INTO students VALUES ('Asha', 84), ('Vikku', 99), ('Rohan', 91);
SELECT name, score FROM students ORDER BY score DESC LIMIT 1;""",
            expectedSubstring = "Vikku"
        ),
        CodingChallenge(
            id = "js_reverse_words",
            languageId = "javascript",
            title = "Reverse Words in Sentence",
            difficulty = "Medium",
            prompt = "Reverse the word order of \"Code Learn Build Grow\" and log \"Grow Build Learn Code\".",
            starterCode = """const text = "Code Learn Build Grow";
const reversed = text.split(" ").reverse().join(" ");
console.log(reversed);""",
            expectedSubstring = "Grow Build Learn Code"
        )
    )
}
