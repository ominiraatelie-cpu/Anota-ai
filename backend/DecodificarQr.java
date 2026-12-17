import com.google.zxing.*; import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.awt.image.BufferedImage; import java.io.*; import java.util.*;
import javax.imageio.ImageIO;
/** Decodifica o QR de uma foto de cupom (uso da CLI da Muse).
    Imprime so o conteudo do QR no stdout. */
public class DecodificarQr {
  static String tenta(BufferedImage img){
    int w=img.getWidth(),h=img.getHeight(); int[] px=new int[w*h];
    img.getRGB(0,0,w,h,px,0,w);
    Map<DecodeHintType,Object> dicas=new EnumMap<>(DecodeHintType.class);
    dicas.put(DecodeHintType.TRY_HARDER,Boolean.TRUE);
    dicas.put(DecodeHintType.POSSIBLE_FORMATS,Arrays.asList(BarcodeFormat.QR_CODE));
    try{ return new QRCodeReader().decode(new BinaryBitmap(
      new HybridBinarizer(new RGBLuminanceSource(w,h,px))),dicas).getText(); }
    catch(Exception e){ return null; }
  }
  public static void main(String[] a) throws Exception {
    BufferedImage img=ImageIO.read(new File(a[0]));
    if(img==null){ System.err.println("nao consegui abrir a imagem"); System.exit(2); }
    String r=tenta(img);
    if(r==null) for(double esc:new double[]{0.5,0.75,1.5}){
      BufferedImage s=new BufferedImage((int)(img.getWidth()*esc),
        (int)(img.getHeight()*esc),BufferedImage.TYPE_INT_RGB);
      s.getGraphics().drawImage(img,0,0,s.getWidth(),s.getHeight(),null);
      r=tenta(s); if(r!=null)break;
    }
    if(r==null){ System.err.println("QR nao encontrado na foto"); System.exit(1); }
    System.out.println(r);
  }
}
