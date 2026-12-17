package util;

import java.io.IOException;
import java.io.InputStream;

public interface ClassCollector {
     ClassData collect(InputStream in) throws IOException;
}
