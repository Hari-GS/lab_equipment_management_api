# **Chapter 1 – Spring Boot Fundamentals: Complete Explanation**

Let's understand these concepts from the ground up, using **LabVault** as our practical example.

Your goal isn't just to memorize Spring annotations. You should understand:

1. What happens internally when a Spring Boot application starts.

2. How Spring creates and manages objects.

3. How Spring discovers your classes.

4. How Spring automatically configures infrastructure.

5. How Maven and Spring Boot manage dependencies.

We'll go concept by concept, with examples, internal explanations, and interview questions.

# **1. Application Context**

## **First, what problem does Spring solve?**

Imagine you're building LabVault without Spring.

You have these Java classes:

- `LabController`

- `LabService`

- `LabRepository`

- `EquipmentService`

- `EquipmentRepository`

Your `LabController` needs `LabService`.

Your `LabService` needs `LabRepository`.

Without a dependency injection framework, you might manually create objects:

```
public class LabController {

    private LabService labService;

    public LabController() {
        LabRepository repository = new LabRepository();
        this.labService = new LabService(repository);
    }
}
```

This looks simple, but imagine doing this throughout a large application.

Problems start appearing:

- You are responsible for creating every dependency.

- Classes become tightly coupled.

- Managing object lifecycles becomes difficult.

- Replacing implementations becomes harder.

- Testing becomes more complicated.

Spring solves this problem using **IoC (Inversion of Control)** and **Dependency Injection (DI)**.

## **What is IoC?**

IoC means Inversion of Control.

Normally, your application code controls object creation.

With IoC, you hand over that responsibility to a framework.

In Spring:

- You define the classes.

- Spring creates the necessary objects.

- Spring manages their lifecycles.

- Spring injects dependencies into other objects.

Instead of you controlling object creation, Spring controls it.

That's Inversion of Control.

## **What is ApplicationContext?**

Important concept

The `ApplicationContext` is Spring's IoC container.

Think of it as the central place where Spring manages the application's objects and configuration.

For example, imagine LabVault has these classes:

```
@Service
public class LabService {
}

@Repository
public class LabRepository {
}

@RestController
public class LabController {
}
```

When Spring starts, it discovers these classes, creates their objects (beans), and manages them inside the application context.

Conceptually:

![](C:/Users/sakth/AppData/Roaming/marktext/images/8ec05584661cd6051c6cf200da347778959955de.png)

The application context also provides access to:

- Configuration information.

- Environment properties.

- Application events.

- Resource loading.

- Bean lifecycle management.

### **How does dependency injection happen?**

Let's implement a simple example.

**LabRepository.java**

```
@Repository
public class LabRepository {

    public String findLab() {
        return "Computer Science Laboratory";
    }
}
```

**LabService.java**

```
@Service
public class LabService {

    private final LabRepository labRepository;

    public LabService(LabRepository labRepository) {
        this.labRepository = labRepository;
    }

    public String getLab() {
        return labRepository.findLab();
    }
}
```

**LabController.java**

```
@RestController
public class LabController {

    private final LabService labService;

    public LabController(LabService labService) {
        this.labService = labService;
    }

    @GetMapping("/labs")
    public String getLabs() {
        return labService.getLab();
    }
}
```

Notice something important.

We never wrote:

```
new LabService();
```

Or:

```
new LabRepository();
```

Spring creates those objects and injects them into the constructors.

This is constructor-based dependency injection.

### **What is a Bean?**

A bean is simply an object that is instantiated, assembled, and managed by the Spring IoC container.

For example:

- `LabService` object → Spring Bean.

- `LabRepository` object → Spring Bean.

- `LabController` object → Spring Bean.

But remember:

**Not every Java object is a Spring bean.**

For example:

```
String name = new String("LabVault");
```

This is an ordinary Java object. Spring doesn't automatically manage it.

An object becomes a Spring bean when it is registered with the container, either through component scanning or explicit configuration such as `@Bean`.

### **How long does a Bean live?**

By default, Spring beans have singleton scope.

This means Spring normally creates one instance of a bean per application context and reuses it wherever required.

Other scopes include:

- Singleton

- Prototype

- Request

- Session

For a typical Spring Boot backend, singleton is the most commonly used scope.

**Important:** Singleton does not mean the object is globally managed by Java. It means Spring maintains one instance within that application context.

# **2. Component Scanning**

Now you know what a bean is.

But how does Spring discover your Java classes and know which objects it should manage?

That's where component scanning comes in.

## **What is Component Scanning?**

Component scanning is the process through which Spring searches specified packages for classes annotated with Spring component annotations.

Some common annotations are:

| Annotation        | Typical responsibility           |
| ----------------- | -------------------------------- |
| `@Component`      | General Spring-managed component |
| `@Service`        | Business logic                   |
| `@Repository`     | Data access                      |
| `@Controller`     | MVC controller                   |
| `@RestController` | REST API controller              |

These annotations allow Spring to identify classes that should become beans.

For example:

```
@Service
public class EquipmentService {
}
```

Spring discovers `EquipmentService` during component scanning and registers it as a bean.

## **Where should the main application class be located?**

This is extremely important.

Imagine this project structure:

```
com.labvault
│
├── LabVaultApplication.java
│
├── controller
│   └── LabController.java
│
├── service
│   └── LabService.java
│
├── repository
│   └── LabRepository.java
│
├── entity
│   └── Lab.java
│
└── config
    └── SecurityConfig.java
```

Your main class:

```
package com.labvault;

@SpringBootApplication
public class LabVaultApplication {

    public static void main(String[] args) {
        SpringApplication.run(
            LabVaultApplication.class, args
        );
    }
}
```

Why did we place the main class inside `com.labvault`?

Because `@SpringBootApplication` enables component scanning from the package containing the main application class, including its subpackages, by default.

Therefore, Spring can discover:

- `com.labvault.controller`

- `com.labvault.service`

- `com.labvault.repository`

- `com.labvault.config`

But consider this structure:

```
com.labvault
│
├── LabVaultApplication.java
│
└── service
    └── LabService.java

com.other
└── controller
    └── LabController.java
```

By default, `com.other` is outside the component scan starting at `com.labvault`.

Spring won't automatically discover that controller.

You would need to configure additional scan packages.

### **Why is the root package recommended?**

Because it gives Spring a common package boundary from which to discover your application components.

It also makes your project structure predictable and avoids accidentally missing beans.

Remember this

Place the main Spring Boot application class in the root package above your controllers, services, repositories, and configuration packages.

# **3. Auto-Configuration**

This is one of the most important Spring Boot concepts.

## **First, understand the problem**

Imagine you want to build a REST API using Spring MVC.

Traditionally, setting up a Spring application could require considerable manual configuration:

- Configure the web infrastructure.

- Register necessary beans.

- Configure JSON serialization.

- Configure database connections.

- Configure transaction management.

- Configure persistence integration.

Spring Boot reduces this manual work.

It provides **Auto-Configuration**.

## **What is Auto-Configuration?**

Auto-configuration is Spring Boot's mechanism for automatically configuring application infrastructure based on:

1. Dependencies available on the classpath.

2. Existing beans in the application context.

3. Configuration properties.

4. Conditional configuration rules.

Let's understand this with LabVault.

Suppose you add these dependencies:

- Spring Web

- Spring Data JPA

- PostgreSQL Driver

Spring Boot recognizes the libraries and attempts to configure the relevant infrastructure.

![](C:/Users/sakth/AppData/Roaming/marktext/images/9a1a0b56b5ef7f3eb8063bc144c1f7dd1d2a6a45.png)

You don't need to manually configure every piece of infrastructure.

However, auto-configuration doesn't magically configure everything. For example, adding a PostgreSQL driver alone does not provide your database credentials. You still need appropriate connection configuration.

## **How does Spring Boot know what to configure?**

It uses conditional annotations.

For example, Spring Boot has conditions such as:

- `@ConditionalOnClass` – Configure something if a particular class is available.

- `@ConditionalOnMissingBean` – Configure a default bean if you haven't already provided one.

- `@ConditionalOnProperty` – Configure something depending on a property value.

Imagine Spring Boot wants to provide a default `DataSource`.

Conceptually:

```
@Configuration
@ConditionalOnClass(DataSource.class)
@ConditionalOnMissingBean(DataSource.class)
public class DatabaseAutoConfiguration {

    // Default database configuration
}
```

This is illustrative code, not the exact internal Spring Boot implementation.

The important idea:

If the required class is available and you haven't already configured your own bean, Spring Boot may provide a default configuration.

You can customize or replace many auto-configured components by providing your own configuration.

## **What is the** `--debug` **report?**

This is something you should actually experiment with.

Spring Boot provides a condition evaluation report that explains which auto-configuration conditions matched and which didn't.

Run your application with the `--debug` argument.

Using Maven:

```
mvn spring-boot:run -Dspring-boot.run.arguments=--debug
```

Or when running a packaged JAR:

```
java -jar target/labvault.jar --debug
```

You'll see a report containing sections such as:

- Positive matches

- Negative matches

- Exclusions

- Unconditional classes

### **What are positive matches?**

These are auto-configurations whose conditions were satisfied.

For example, Spring Boot may have found the required classes and configured relevant web infrastructure.

### **What are negative matches?**

These are auto-configurations whose conditions weren't satisfied.

For example, a particular configuration might not be activated because a required class isn't present.

**Why should you understand this?**

Imagine your database configuration isn't working.

Instead of randomly changing annotations and properties, you can inspect the condition evaluation report to understand which auto-configurations were applied or skipped.

This is also useful when diagnosing unexpected default beans.

# **4. Spring Boot Starters**

## **First, understand the dependency problem**

Imagine LabVault needs these capabilities:

- REST API development.

- JSON serialization and deserialization.

- Spring MVC.

- Embedded Tomcat server.

To build this functionality, you need multiple libraries.

You could manually add each dependency to `pom.xml`.

But this creates unnecessary work:

- You need to identify all required libraries.

- You need to choose compatible versions.

- You need to manage transitive dependencies.

- You need to avoid version conflicts.

Spring Boot solves much of this through **Starters**.

## **What is a Starter?**

A Spring Boot Starter is a convenient dependency descriptor that groups together the libraries commonly needed for a particular functionality.

For example:

```
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-web</artifactId>
</dependency>
```

By adding this dependency, you bring in the typical dependencies required for Spring MVC web development.

Similarly:

| Starter                          | Purpose                              |
| -------------------------------- | ------------------------------------ |
| `spring-boot-starter-web`        | Build web applications and REST APIs |
| `spring-boot-starter-data-jpa`   | Database persistence using JPA       |
| `spring-boot-starter-security`   | Application security                 |
| `spring-boot-starter-validation` | Input validation                     |
| `spring-boot-starter-test`       | Testing support                      |

For LabVault, these starters will become useful as we implement the corresponding features.

## **What happens internally?**

Let's say you add:

```
<artifactId>spring-boot-starter-web</artifactId>
```

This starter brings in dependencies such as:

- Spring MVC

- Spring Web

- Embedded Tomcat (for the standard servlet-based setup)

- JSON processing libraries

These are examples of its dependency ecosystem, not necessarily an exhaustive list.

Now connect this to the previous concept.

**Starter + Auto-Configuration = Less manual configuration.**

The starter brings the required libraries into your project.

Auto-configuration detects those libraries and configures the relevant infrastructure where the conditions are satisfied.

These are two different things. Don't confuse them.

# **5.** `@ConfigurationProperties`

This is a preview concept in your Chapter 1 learning roadmap.

First, understand externalized configuration.

## **What is externalized configuration?**

Imagine LabVault needs some configurable values:

- Application name.

- Maximum booking duration.

- Default pagination size.

- Support email.

- Database connection details.

One bad approach would be hardcoding these values:

```
public class BookingService {

    private int maxBookingDays = 30;

}
```

What if the maximum booking duration changes?

You would have to modify the Java code and rebuild the application.

Instead, Spring Boot supports externalized configuration.

For example, in `application.yml`:

```
spring:
  application:
    name: labvault

labvault:
  booking:
    max-duration-days: 30
    allow-cancellation: true
```

Now the configuration values live outside your Java business logic.

## **What is** `@Value`**?**

Spring provides `@Value` to inject individual configuration values.

Example:

```
@Value("${labvault.booking.max-duration-days}")
private int maxBookingDays;
```

Another property:

```
@Value("${labvault.booking.allow-cancellation}")
private boolean allowCancellation;
```

This works.

But imagine you have 20 configuration properties.

You might end up scattering multiple `@Value` annotations across different classes.

This can become difficult to organize and maintain.

## **What is** `@ConfigurationProperties`**?**

It allows you to bind a group of related external configuration properties to a single Java class.

Instead of scattered configuration values, you get one type-safe configuration object.

For example:

**application.yml**

```
labvault:
  booking:
    max-duration-days: 30
    allow-cancellation: true
    default-page-size: 20
```

**BookingProperties.java**

```
@ConfigurationProperties(prefix = "labvault.booking")
public record BookingProperties(
    int maxDurationDays,
    boolean allowCancellation,
    int defaultPageSize
) {
}
```

With configuration properties scanning enabled:

```
@SpringBootApplication
@ConfigurationPropertiesScan
public class LabVaultApplication {

    public static void main(String[] args) {
        SpringApplication.run(
            LabVaultApplication.class, args
        );
    }
}
```

You can inject the configuration object:

```
@Service
public class BookingService {

    private final BookingProperties properties;

    public BookingService(BookingProperties properties) {
        this.properties = properties;
    }

    public void checkBookingDuration() {

        int maximumDays = properties.maxDurationDays();

        System.out.println(maximumDays);
    }
}
```

Now all booking-related configuration is grouped into one object.

![](C:/Users/sakth/AppData/Roaming/marktext/images/016be660d3f662c5a96487225929a2c81de9807e.png)

### **Why is it called type-safe?**

Because the properties are represented by Java fields or record components with specific types.

For example:

| Configuration        | Java type  |
| -------------------- | ---------- |
| Maximum booking days | `int`      |
| Allow cancellation   | `boolean`  |
| Application name     | `String`   |
| Timeout              | `Duration` |

Spring Boot converts supported configuration values into their corresponding Java types.

You can also introduce validation using Jakarta Bean Validation annotations, so invalid configuration is detected when the application starts.

### `@Value` **vs** `@ConfigurationProperties`

| `@Value`                          | `@ConfigurationProperties`          |
| --------------------------------- | ----------------------------------- |
| Individual property injection     | Grouped property binding            |
| Convenient for isolated values    | Better for structured configuration |
| Uses property expressions         | Uses a defined prefix               |
| Less structured                   | Type-safe configuration object      |
| Limited built-in metadata support | Supports configuration metadata     |

**My recommendation:** Use `@ConfigurationProperties` for related application settings, especially as your project grows.

# **6. Maven Dependency Management**

Now let's understand Maven.

You already know that Spring Boot applications use dependencies.

But who downloads those dependencies? Where are they stored? How are versions managed?

That's where Maven comes in.

## **What is Maven?**

Maven is a Java build automation and dependency management tool.

It helps you:

- Download external libraries.

- Manage dependency versions.

- Compile Java code.

- Run tests.

- Package applications.

- Manage build lifecycles.

Maven uses a file called:

```
pom.xml
```

POM stands for Project Object Model.

This is the central configuration file for a Maven project.

## **Understanding a dependency**

Consider this example:

```
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-jpa</artifactId>
</dependency>
```

Let's understand its components.

| Element      | Meaning                                       |
| ------------ | --------------------------------------------- |
| `groupId`    | Organization or project namespace             |
| `artifactId` | Specific library or artifact name             |
| `version`    | Dependency version, if specified or inherited |
| `scope`      | When the dependency is available              |

Together, `groupId` and `artifactId` identify a Maven artifact.

## **Where does Maven download dependencies?**

Maven typically downloads dependencies from remote repositories, such as Maven Central.

It stores downloaded artifacts in your local Maven repository.

On Windows, the default location is:

```
C:\Users\<username>\.m2\repository
```

For example, if you add Spring Web to your project, Maven resolves its dependencies and downloads the required artifacts.

It doesn't need to download everything again every time you build.

## **What are transitive dependencies?**

This is an important interview concept.

Imagine:

Your project depends on Library A.

Library A depends on Library B.

Library B depends on Library C.

Your project might need Library C even though you never explicitly declared it.

This is called a **transitive dependency**.

![](C:/Users/sakth/AppData/Roaming/marktext/images/7aa1bd0a21c70a40dac5395de0a3d9f1bee60b24.png)

This is why adding one Spring Boot starter can bring multiple libraries into your application.

## **What is Maven dependency management?**

Imagine your application uses:

- Spring Web version X.

- Spring Data JPA version Y.

- Hibernate version Z.

What if those versions are incompatible?

Your application might fail at runtime or during compilation.

Spring Boot simplifies version management using its dependency management setup.

Typically, a Spring Boot Maven project uses either:

1. `spring-boot-starter-parent`

2. The `spring-boot-dependencies` BOM (Bill of Materials), imported into dependency management.

A BOM provides a coordinated set of dependency versions.

For example, a project using the Spring Boot parent can declare:

```
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.0.0</version>
    <relativePath/>
</parent>
```

Then declare dependencies:

```
<dependencies>

    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>

    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>

</dependencies>
```

Notice something?

We haven't specified versions for the individual starters.

The Spring Boot dependency management configuration supplies the managed versions.

This helps maintain compatibility across the Spring Boot dependency ecosystem.

### **What is the difference between** `dependencies` **and** `dependencyManagement`**?**

This is another common interview question.

`dependencies`**:**

Declares libraries that your project actually needs.

`dependencyManagement`**:**

Defines the versions and configuration to use when those dependencies are declared. It does not, by itself, add the dependencies to your project.

Example:

```
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.example</groupId>
            <artifactId>example-library</artifactId>
            <version>1.0.0</version>
        </dependency>
    </dependencies>
</dependencyManagement>
```

This manages the version.

You still need to declare the dependency under the project's actual `<dependencies>` section to use it.

### **Useful Maven commands**

| Command                  | Purpose                                                        |
| ------------------------ | -------------------------------------------------------------- |
| `mvn clean`              | Removes previous build output                                  |
| `mvn compile`            | Compiles application code                                      |
| `mvn test`               | Runs tests                                                     |
| `mvn package`            | Packages the application                                       |
| `mvn clean install`      | Builds, tests, packages, and installs the artifact locally     |
| `mvn dependency:tree`    | Displays the dependency hierarchy                              |
| `mvn help:effective-pom` | Displays the effective POM after inheritance and configuration |

One command I particularly recommend understanding:

```
mvn dependency:tree
```

It helps you investigate which library introduced a particular transitive dependency and identify dependency conflicts.

# **7. How all these concepts work together**

Now let's connect everything.

When you start LabVault using:

```
mvn spring-boot:run
```

A simplified version of what happens internally:

1. **Maven builds the application**

   Maven resolves dependencies, compiles Java code and prepares the application to run.

2. **Spring Boot starts**

   `SpringApplication.run()` initiates the Spring Boot application startup process.

3. **ApplicationContext is created**

   Spring creates the IoC container, which manages application beans.

4. **Component scanning happens**

   Spring discovers annotated classes such as `@Service`, `@Repository` and `@RestController`.

5. **Auto-configuration happens**

   Spring Boot evaluates available dependencies, existing beans and configuration to configure infrastructure.

6. **Beans are created and dependencies injected**

   Spring creates the required objects and wires their dependencies.

7. **Application becomes ready**

   The application finishes startup and begins accepting requests.

This is a simplified conceptual lifecycle. The actual startup process involves additional steps, and some configuration and bean registration activities overlap.

# **8. Chapter 1 Interview Preparation**

Your requirements document has a specific interview preparation list in section 6.1. Let's turn it into a revision sheet.

PROJECT-REQUIREMENTS.md

Try answering these without looking at the explanations above.

**Chapter 1 self-test**

0/13 mastered

Try answering each question aloud before revealing the suggested answer.

**1****.** **What problem does Spring solve?**

Reveal answer

**2****.** **What is IoC? What is dependency injection?**

Reveal answer

**3****.** **What is the Spring IoC container?**

Reveal answer

**4****.** **BeanFactory vs ApplicationContext?**

Reveal answer

**5****.** **What is a Spring bean?**

Reveal answer

**6****.** **How are beans discovered or registered?**

Reveal answer

**7****.** **What is component scanning?**

Reveal answer

**8****.** **What is auto-configuration?**

Reveal answer

**9****.** **How can auto-configuration be influenced or backed off?**

Reveal answer

**10****.** **What is a Spring Boot starter?**

Reveal answer

**11****.** **What are @Configuration and @Bean?**

Reveal answer

**12****.** **@ConfigurationProperties vs scattered @Value?**

Reveal answer

**13****.** **How does Maven dependency management work?**
