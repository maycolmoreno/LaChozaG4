package com.lachozag4.pisip.infraestructura.sri;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

import javax.xml.crypto.dom.DOMStructure;
import javax.xml.crypto.dsig.CanonicalizationMethod;
import javax.xml.crypto.dsig.DigestMethod;
import javax.xml.crypto.dsig.Reference;
import javax.xml.crypto.dsig.SignatureMethod;
import javax.xml.crypto.dsig.SignedInfo;
import javax.xml.crypto.dsig.Transform;
import javax.xml.crypto.dsig.XMLObject;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.keyinfo.KeyInfo;
import javax.xml.crypto.dsig.keyinfo.KeyInfoFactory;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

/**
 * Firma una factura del SRI con la firma electronica (.p12) en formato XAdES-BES, firma envuelta, con SHA-1 y
 * RSA-SHA1 como pide la ficha tecnica del SRI.
 */
public class XadesBesFirmador {

	static final String DS = "http://www.w3.org/2000/09/xmldsig#";
	static final String XADES = "http://uri.etsi.org/01903/v1.3.2#";

	private final PrivateKey llave;
	private final X509Certificate certificado;
	private final SecureRandom aleatorio = new SecureRandom();

	/** Datos de una firma sin firmar nada: para mostrarlos y validar el archivo al cargarlo. */
	public record InfoFirma(String titular, java.time.LocalDate validoDesde, java.time.LocalDate validoHasta) {
	}

	private record Cargada(PrivateKey llave, X509Certificate certificado) {
	}

	public XadesBesFirmador(String rutaP12, char[] clave) {
		this(leerArchivo(rutaP12), clave);
	}

	public XadesBesFirmador(byte[] p12, char[] clave) {
		Cargada c = cargar(p12, clave);
		try {
			c.certificado().checkValidity();
		} catch (java.security.cert.CertificateExpiredException e) {
			throw new IllegalStateException("La firma electrónica está vencida", e);
		} catch (java.security.cert.CertificateNotYetValidException e) {
			throw new IllegalStateException("La firma electrónica todavía no está vigente", e);
		}
		this.llave = c.llave();
		this.certificado = c.certificado();
	}

	/** Abre el archivo con la clave y devuelve a nombre de quien esta y su vigencia (sin exigir que este vigente). */
	public static InfoFirma inspeccionar(byte[] p12, char[] clave) {
		X509Certificate c = cargar(p12, clave).certificado();
		return new InfoFirma(titularDe(c), c.getNotBefore().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate(),
				c.getNotAfter().toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate());
	}

	private static byte[] leerArchivo(String rutaP12) {
		try {
			return java.nio.file.Files.readAllBytes(java.nio.file.Path.of(rutaP12));
		} catch (java.io.IOException | RuntimeException e) {
			throw new IllegalStateException("No se pudo abrir la firma electrónica: revisa la ruta del archivo", e);
		}
	}

	private static Cargada cargar(byte[] p12, char[] clave) {
		try {
			KeyStore ks = KeyStore.getInstance("PKCS12");
			ks.load(new ByteArrayInputStream(p12), clave);
			String alias = null;
			for (var e = ks.aliases(); e.hasMoreElements();) {
				String a = e.nextElement();
				if (ks.isKeyEntry(a)) {
					alias = a;
					break;
				}
			}
			if (alias == null)
				throw new IllegalStateException("El archivo de firma no contiene una llave privada");
			return new Cargada((PrivateKey) ks.getKey(alias, clave), (X509Certificate) ks.getCertificate(alias));
		} catch (IllegalStateException e) {
			throw e;
		} catch (java.io.IOException e) {
			String m = String.valueOf(e.getMessage()).toLowerCase();
			if (e.getCause() instanceof java.security.UnrecoverableKeyException || m.contains("password"))
				throw new IllegalStateException("La clave no corresponde a este archivo de firma electrónica", e);
			throw new IllegalStateException("El archivo no es una firma electrónica válida (.p12)", e);
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo cargar la firma electrónica: " + e.getMessage(), e);
		}
	}

	private static String titularDe(X509Certificate c) {
		try {
			for (var rdn : new javax.naming.ldap.LdapName(c.getSubjectX500Principal().getName()).getRdns())
				if ("CN".equalsIgnoreCase(rdn.getType())) return String.valueOf(rdn.getValue());
		} catch (Exception ignorada) {
			// se usa el nombre completo
		}
		return c.getSubjectX500Principal().getName();
	}

	public String firmar(String xml) {
		try {
			DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
			dbf.setNamespaceAware(true);
			dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			Document doc = dbf.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
			Element raiz = doc.getDocumentElement();
			raiz.setIdAttribute("id", true);

			String n = String.valueOf(100_000 + aleatorio.nextInt(900_000));
			String idFirma = "Signature" + n;
			String idPropiedades = "SignedProperties" + n;
			String idKeyInfo = "Certificate" + n;
			String idReferencia = "Reference-ID-" + n;
			String idObjeto = "XadesObjectId-" + n;

			XMLSignatureFactory fac = XMLSignatureFactory.getInstance("DOM");
			DigestMethod sha1 = fac.newDigestMethod(DigestMethod.SHA1, null);

			Element qualifying = crearPropiedadesXades(doc, idFirma, idPropiedades, idReferencia);
			Element signedProps = (Element) qualifying.getFirstChild();

			Reference refPropiedades = fac.newReference("#" + idPropiedades, sha1, null,
					"http://uri.etsi.org/01903#SignedProperties", "SignedPropertiesRef" + n);
			Reference refKeyInfo = fac.newReference("#" + idKeyInfo, sha1);
			Reference refComprobante = fac.newReference("#comprobante", sha1,
					Collections.singletonList(fac.newTransform(Transform.ENVELOPED, (TransformParameterSpec) null)), null,
					idReferencia);

			SignedInfo signedInfo = fac.newSignedInfo(
					fac.newCanonicalizationMethod(CanonicalizationMethod.INCLUSIVE, (C14NMethodParameterSpec) null),
					fac.newSignatureMethod(SignatureMethod.RSA_SHA1, null),
					List.of(refPropiedades, refKeyInfo, refComprobante));

			KeyInfoFactory kif = fac.getKeyInfoFactory();
			KeyInfo keyInfo = kif.newKeyInfo(
					List.of(kif.newX509Data(Collections.singletonList(certificado)),
							kif.newKeyValue(certificado.getPublicKey())),
					idKeyInfo);

			XMLObject objeto = fac.newXMLObject(Collections.singletonList(new DOMStructure(qualifying)), idObjeto, null,
					null);
			XMLSignature firma = fac.newXMLSignature(signedInfo, keyInfo, Collections.singletonList(objeto), idFirma,
					"SignatureValue" + n);

			DOMSignContext ctx = new DOMSignContext(llave, raiz);
			ctx.setDefaultNamespacePrefix("ds");
			ctx.setIdAttributeNS(signedProps, null, "Id");
			ctx.setIdAttributeNS(raiz, null, "id");
			firma.sign(ctx);

			return serializar(doc);
		} catch (Exception e) {
			throw new IllegalStateException("No se pudo firmar la factura: " + e.getMessage(), e);
		}
	}

	private Element crearPropiedadesXades(Document doc, String idFirma, String idPropiedades, String idReferencia)
			throws Exception {
		Element qp = doc.createElementNS(XADES, "etsi:QualifyingProperties");
		qp.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:etsi", XADES);
		qp.setAttributeNS("http://www.w3.org/2000/xmlns/", "xmlns:ds", DS);
		qp.setAttribute("Target", "#" + idFirma);

		Element sp = doc.createElementNS(XADES, "etsi:SignedProperties");
		sp.setAttribute("Id", idPropiedades);
		qp.appendChild(sp);

		Element ssp = hijo(doc, sp, "etsi:SignedSignatureProperties");
		hijo(doc, ssp, "etsi:SigningTime")
				.setTextContent(OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")));

		Element cert = hijo(doc, hijo(doc, ssp, "etsi:SigningCertificate"), "etsi:Cert");
		Element certDigest = hijo(doc, cert, "etsi:CertDigest");
		Element dm = doc.createElementNS(DS, "ds:DigestMethod");
		dm.setAttribute("Algorithm", DigestMethod.SHA1);
		certDigest.appendChild(dm);
		hijo(doc, certDigest, "ds:DigestValue", DS).setTextContent(
				Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest(certificado.getEncoded())));
		Element issuer = hijo(doc, cert, "etsi:IssuerSerial");
		hijo(doc, issuer, "ds:X509IssuerName", DS).setTextContent(certificado.getIssuerX500Principal().getName());
		BigInteger serie = certificado.getSerialNumber();
		hijo(doc, issuer, "ds:X509SerialNumber", DS).setTextContent(serie.toString());

		Element sdop = hijo(doc, sp, "etsi:SignedDataObjectProperties");
		Element fmt = hijo(doc, sdop, "etsi:DataObjectFormat");
		fmt.setAttribute("ObjectReference", "#" + idReferencia);
		hijo(doc, fmt, "etsi:Description").setTextContent("contenido comprobante");
		hijo(doc, fmt, "etsi:MimeType").setTextContent("text/xml");
		return qp;
	}

	private static Element hijo(Document doc, Element padre, String nombre) {
		return hijo(doc, padre, nombre, XADES);
	}

	private static Element hijo(Document doc, Element padre, String nombre, String ns) {
		Element e = doc.createElementNS(ns, nombre);
		padre.appendChild(e);
		return e;
	}

	private static String serializar(Document doc) throws Exception {
		Transformer t = TransformerFactory.newInstance().newTransformer();
		t.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
		t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
		StringWriter sw = new StringWriter();
		t.transform(new DOMSource(doc), new StreamResult(sw));
		return sw.toString();
	}
}
