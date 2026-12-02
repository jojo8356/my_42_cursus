ImagesToChar — exercise 01

From this directory, build the packaged classes and runnable JAR:

  mkdir -p target
  javac -encoding UTF-8 -d target \
    src/java/fr/_42/printer/logic/ImageConverter.java \
    src/java/fr/_42/printer/app/Main.java
  cp -R src/resources target/
  jar cfm target/images-to-chars-printer.jar src/manifest.txt \
    -C target fr -C target resources

Run the bundled 16x16 BMP without an external file path:

  java -jar target/images-to-chars-printer.jar
