package demo;

import java.io.IOException;
import java.io.Reader;
import java.io.UnsupportedEncodingException;
import java.util.HashSet;
import java.util.Set;
import javax.servlet.annotation.WebServlet;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.apache.commons.io.input.XmlStreamReader;
import org.apache.commons.io.input.XmlStreamReaderException;
import org.jboss.logging.Logger;

@WebServlet("/imports")
public class ImportServlet extends HttpServlet {
    private static final Logger LOG = Logger.getLogger(ImportServlet.class);

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        String type = request.getContentType();
        if (type == null || !"application/xml".equalsIgnoreCase(type.split(";", 2)[0].trim())) {
            response.setStatus(415);
            response.getWriter().print("{\"error\":\"Expected application/xml\"}");
            return;
        }

        // Suppliers may use different XML encodings. The server caps uploads at 64 KiB.
        try (Reader input = new XmlStreamReader(request.getInputStream())) {
            Summary result = readOrders(input);
            LOG.infof("Validated %d orders containing %d units", result.orders(), result.units());
            response.getWriter().printf("{\"orders\":%d,\"units\":%d}", result.orders(), result.units());
        } catch (XMLStreamException | XmlStreamReaderException | UnsupportedEncodingException invalid) {
            response.setStatus(400);
            response.getWriter().print("{\"error\":\"Invalid order file\"}");
        }
    }

    private record Summary(int orders, int units) {}

    private static Summary readOrders(Reader input) throws XMLStreamException {
        XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        XMLStreamReader xml = factory.createXMLStreamReader(input);
        try {
            Set<String> ids = new HashSet<>();
            int units = 0;
            require(xml.nextTag() == XMLStreamConstants.START_ELEMENT);
            requireElement(xml, "orders", 0);
            while (xml.nextTag() == XMLStreamConstants.START_ELEMENT) {
                requireElement(xml, "order", 1);
                require(xml.getAttributeName(0).equals(new QName("id")));
                String id = xml.getAttributeValue(0);
                require(id.matches("ORD-[0-9]{4}") && ids.add(id));

                require(xml.nextTag() == XMLStreamConstants.START_ELEMENT);
                requireElement(xml, "quantity", 0);
                String quantity = xml.getElementText().trim();
                require(quantity.matches("[1-9][0-9]{0,3}"));
                units += Integer.parseInt(quantity);
                require(xml.nextTag() == XMLStreamConstants.END_ELEMENT);
            }
            require(!ids.isEmpty());
            // Finish parsing so trailing malformed content cannot be accepted.
            while (xml.hasNext()) {
                xml.next();
            }
            return new Summary(ids.size(), units);
        } finally {
            xml.close();
        }
    }

    private static void requireElement(XMLStreamReader xml, String name, int attributes)
            throws XMLStreamException {
        require(xml.getName().equals(new QName(name)) && xml.getAttributeCount() == attributes);
    }

    private static void require(boolean valid) throws XMLStreamException {
        if (!valid) {
            throw new XMLStreamException("Invalid order file");
        }
    }
}
