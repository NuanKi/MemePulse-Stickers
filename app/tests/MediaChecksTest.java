package io.github.nuanki.memepulse;
import java.nio.file.*;
public class MediaChecksTest {
    public static void main(String[] args)throws Exception{
        Path dir=Paths.get(args[0]);int count=0;
        try(java.util.stream.Stream<Path> paths=Files.walk(dir)){
            for(Path p:(Iterable<Path>)paths::iterator)if(Files.isRegularFile(p)&&p.toString().matches(".*\\.(webp|opus|png)$")){
                try{MediaChecks.check(p.getFileName().toString(),Files.readAllBytes(p));count++;}
                catch(Exception e){throw new AssertionError(p+" "+e,e);}
            }
        }
        try{MediaChecks.check("broken.webp",new byte[100]);throw new AssertionError();}catch(java.io.IOException expected){}
        System.out.println("MediaChecks: "+count+" assets + malformed WebP passed");
    }
}
