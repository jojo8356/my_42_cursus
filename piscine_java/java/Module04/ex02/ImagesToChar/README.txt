ImagesToChar — exercise 02

This version uses JCommander for --white/--black/--help and JCDP for ANSI
background colors. Dependencies are declared in pom.xml; Maven packages them
into the single executable JAR.

From this directory:

  mvn clean package
  java -jar target/images-to-chars-printer.jar --white=RED --black=GREEN
  java -jar target/images-to-chars-printer.jar --help

Colors are the JCDP BColor enum values. The included BMP is loaded as a classpath
resource; no image path is required at runtime.
