ImagesToChar — exercise 00

From this directory, compile the two packaged Java sources:

  mkdir -p target
  javac -encoding UTF-8 -d target \
    src/java/fr/_42/printer/logic/ImageConverter.java \
    src/java/fr/_42/printer/app/Main.java

Run with a BMP file and one character for each pixel class:

  java -cp target fr._42.printer.app.Main . 0 /absolute/path/to/image.bmp

White or light pixels use the first character; dark pixels use the second.
The converter rejects unsupported/corrupt image files and reports an error
without printing a partial image.
