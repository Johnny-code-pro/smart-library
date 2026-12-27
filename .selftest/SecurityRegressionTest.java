import com.library.util.*;
import javax.servlet.http.HttpSession;
import java.lang.reflect.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** 安全边界与 JDBC 故障注入回归；动态代理不访问真实 SMTP。 */
public class SecurityRegressionTest {
    static int passed;
    static void check(boolean value,String name) {
        if(!value) throw new AssertionError(name);
        passed++; System.out.println("PASS "+name);
    }
    static HttpSession session() {
        final Map<String,Object> values=new ConcurrentHashMap<String,Object>();
        return (HttpSession)Proxy.newProxyInstance(SecurityRegressionTest.class.getClassLoader(),new Class[]{HttpSession.class},new InvocationHandler(){
            public Object invoke(Object p,Method m,Object[] a) {
                if(m.getName().equals("getAttribute")) return values.get(a[0]);
                if(m.getName().equals("setAttribute")){values.put((String)a[0],a[1]);return null;}
                if(m.getName().equals("removeAttribute")){values.remove(a[0]);return null;}
                return null;
            }
        });
    }
    static HttpSession seeded() {
        HttpSession s=session();s.setAttribute(EmailVerifyUtil.KEY_CODE,"123456");
        s.setAttribute(EmailVerifyUtil.KEY_EMAIL,"test@example.com");
        s.setAttribute(EmailVerifyUtil.KEY_EXPIRE,Long.valueOf(System.currentTimeMillis()+300000));return s;
    }
    @SuppressWarnings("unchecked")
    static void transactionFailure() throws Exception {
        final List<String> calls=new ArrayList<String>();
        Connection c=(Connection)Proxy.newProxyInstance(SecurityRegressionTest.class.getClassLoader(),new Class[]{Connection.class},new InvocationHandler(){
            public Object invoke(Object p,Method m,Object[] a) throws Throwable {
                String n=m.getName();calls.add(n);
                if(n.equals("commit"))throw new SQLException("injected commit failure");
                if(n.equals("rollback"))throw new SQLException("injected rollback failure");
                if(n.equals("isClosed"))return false;
                if(n.equals("getAutoCommit"))return false;
                return null;
            }
        });
        Field cf=DBUtil.class.getDeclaredField("CONN_HOLDER");cf.setAccessible(true);
        Field tf=DBUtil.class.getDeclaredField("TX_HOLDER");tf.setAccessible(true);
        ThreadLocal<Connection> ch=(ThreadLocal<Connection>)cf.get(null);
        ThreadLocal<Boolean> th=(ThreadLocal<Boolean>)tf.get(null);ch.set(c);th.set(true);
        SQLException failure=null;try{DBUtil.commit();}catch(SQLException e){failure=e;}
        check(failure!=null&&failure.getMessage().equals("injected commit failure"),"original commit exception retained");
        check(failure.getSuppressed().length==1,"rollback exception suppressed");
        check(calls.contains("rollback")&&calls.contains("close"),"rollback and close attempted");
        check(!calls.contains("setAutoCommit"),"no autoCommit reset after failed commit");
        check(ch.get()==null&&th.get()==null,"thread locals removed after failure");
    }
    public static void main(String[] args)throws Exception {
        HttpSession s=seeded();
        for(int i=0;i<4;i++)check(EmailVerifyUtil.verify(s,"test@example.com","000000")!=null,"wrong code rejected "+i);
        check(EmailVerifyUtil.verify(s,"test@example.com","000000")!=null&&s.getAttribute(EmailVerifyUtil.KEY_CODE)==null,"fifth failure invalidates code");
        s=seeded();s.setAttribute(EmailVerifyUtil.KEY_EXPIRE,Long.valueOf(1));
        check(EmailVerifyUtil.verify(s,"test@example.com","123456")!=null,"expired rejected");
        check(EmailVerifyUtil.verify(seeded(),"other@example.com","123456")!=null,"changed mailbox rejected");
        final HttpSession shared=seeded();final AtomicInteger success=new AtomicInteger();
        ExecutorService pool=Executors.newFixedThreadPool(20);final CountDownLatch start=new CountDownLatch(1);
        List<Future<?>> futures=new ArrayList<Future<?>>();
        for(int i=0;i<20;i++) futures.add(pool.submit(new Runnable(){public void run(){try{start.await();if(EmailVerifyUtil.verify(shared,"test@example.com","123456")==null)success.incrementAndGet();}catch(Exception e){throw new RuntimeException(e);}}}));
        start.countDown();for(Future<?> f:futures)f.get();pool.shutdown();
        check(success.get()==1,"20 concurrent consumers only one succeeds");
        String mailbox="audit"+System.nanoTime()+"@example.com";
        HttpSession noMail = session();
        check(!EmailVerifyUtil.issue(noMail,mailbox).isOk(),"missing real SMTP config refuses delivery");
        check(noMail.getAttribute(EmailVerifyUtil.KEY_CODE)==null,"missing config stores no code in session");
        check(EmailVerifyUtil.generateCode().matches("[0-9]{6}"),"secure generator returns six digits");
        transactionFailure();System.out.println("TOTAL PASS="+passed);
    }
}
