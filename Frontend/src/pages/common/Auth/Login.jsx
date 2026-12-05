import React, { useState, useEffect } from 'react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { useToast } from '@/components/ui/use-toast';
import { 
  Eye, 
  EyeOff, 
  CheckCircle,
  ShoppingCart,
  Loader2
} from 'lucide-react';
import { Link, useNavigate } from 'react-router';
import { useDispatch, useSelector } from 'react-redux';
import { googleLogin, login, forgotPassword } from '@/Redux Toolkit/features/auth/authThunk';
import { getAuthorizationProfile } from '@/Redux Toolkit/features/user/userThunks';
import { getHomePath } from '@/utils/capabilities';
import { getUserProfile } from '@/Redux Toolkit/features/user/userThunks';
import { startShift, getCurrentShiftProgress } from '@/Redux Toolkit/features/shiftReport/shiftReportThunks';
import { useTranslation } from 'react-i18next';
import LanguageSwitcher from '@/components/LanguageSwitcher';
import GoogleLoginButton from '@/components/auth/GoogleLoginButton';

const Login = () => {
  const { t } = useTranslation();
  const [showPassword, setShowPassword] = useState(false);
  const [showForgotPassword, setShowForgotPassword] = useState(false);
  const [emailSent, setEmailSent] = useState(false);
  
  const [formData, setFormData] = useState({
    email: '',
    password: ''
  });

  const [forgotEmail, setForgotEmail] = useState('');
  const [mousePosition, setMousePosition] = useState({ x: 0, y: 0 });

  const dispatch = useDispatch();
  const navigate = useNavigate();
  const { toast } = useToast();
  const { error: authError, loading } = useSelector((state) => state.auth);

  useEffect(() => {
    const handleMouseMove = (event) => {
      const { clientX, clientY } = event;
      const x = (clientX / window.innerWidth - 0.5) * 2;
      const y = (clientY / window.innerHeight - 0.5) * 2;
      setMousePosition({ x, y });
    };
    window.addEventListener('mousemove', handleMouseMove);
    return () => window.removeEventListener('mousemove', handleMouseMove);
  }, []);

  const handleInputChange = (e) => {
    const { name, value } = e.target;
    setFormData(prev => ({
      ...prev,
      [name]: value
    }));
  };

  const handleSuccessfulLogin = async (authData) => {
    toast({
      title: t('auth.login.successTitle'),
      description: t('auth.login.successDesc'),
    });

    const user = authData.user;
    const accessToken = authData.accessToken || authData.jwt;
    dispatch(getUserProfile(accessToken));

    const authorizationProfile = await dispatch(getAuthorizationProfile()).unwrap();

    if (
      authorizationProfile.capabilities?.includes('order.create') ||
      user?.role === 'ROLE_BRANCH_CASHIER' ||
      user?.role === 'ROLE_CASHIER'
    ) {
      try {
        await dispatch(getCurrentShiftProgress()).unwrap();
      } catch (shiftError) {
        console.warn("Không thể đọc ca hiện tại:", shiftError);
        try {
          if (shiftError?.status === 404 && user?.branchId) {
            await dispatch(startShift({ branchId: user.branchId, cashierId: user.id })).unwrap();
          }
        } catch (err) {
          console.warn("Không thể tự động bắt đầu ca:", err);
        }
      }
    }

    navigate(getHomePath(authorizationProfile, user));
  };

  const showLoginError = (message) => {
    toast({
      title: t('auth.login.errorTitle'),
      description: message || t('auth.login.errorDescFallback'),
      variant: "destructive",
    });
  };

  const handleLogin = async (e) => {
    e.preventDefault();
    try {
      const resultAction = await dispatch(login(formData));
      if (login.fulfilled.match(resultAction)) {
        await handleSuccessfulLogin(resultAction.payload);
      } else {
        showLoginError(resultAction.payload || authError);
      }
    } catch (error) {
      showLoginError(error.message);
    }
  };

  const handleGoogleCredential = async (credential) => {
    try {
      const resultAction = await dispatch(googleLogin(credential));
      if (googleLogin.fulfilled.match(resultAction)) {
        await handleSuccessfulLogin(resultAction.payload);
      } else {
        showLoginError(resultAction.payload || t('auth.login.googleLoginError'));
      }
    } catch (error) {
      showLoginError(error.message || t('auth.login.googleLoginError'));
    }
  };

  const handleGoogleError = (googleError) => {
    showLoginError(googleError?.message || t('auth.login.googleLoginError'));
  };

  const handleForgotPassword = async (e) => {
    e.preventDefault();
    try {
      const resultAction = await dispatch(forgotPassword(forgotEmail));
      if (forgotPassword.fulfilled.match(resultAction)) {
        toast({
          title: t('auth.forgotPassword.emailSentTitle'),
          description: t('auth.forgotPassword.emailSentDesc'),
        });
        setEmailSent(true);
      } else {
        toast({
          title: t('auth.forgotPassword.errorTitle'),
          description: resultAction.payload || t('auth.forgotPassword.errorDescFallback'),
          variant: "destructive",
        });
      }
    } catch (error) {
      toast({
        title: "Error",
        description: error.message || 'Failed to send reset email',
        variant: "destructive",
      });
    }
  };

  const resetForgotPassword = () => {
    setShowForgotPassword(false);
    setEmailSent(false);
    setForgotEmail('');
  };

  const renderContent = () => {
    if (showForgotPassword) {
      if (emailSent) {
        return (
          <div className="text-center">
            <div className="w-16 h-16 bg-emerald-500/10 rounded-full flex items-center justify-center mx-auto mb-4">
              <CheckCircle className="w-8 h-8 text-emerald-400" />
            </div>
            <h3 className="text-xl font-semibold text-white mb-2">
              {t('auth.forgotPassword.checkEmail')}
            </h3>
            <p className="text-gray-400 mb-6">
              {t('auth.forgotPassword.instructionSent')} <strong>{forgotEmail}</strong>
            </p>
            <div className="space-y-3">
              <Button onClick={resetForgotPassword} className="w-full bg-emerald-600 hover:bg-emerald-500">
                {t('auth.forgotPassword.backToLogin')}
              </Button>
              <p className="text-sm text-gray-400">
                {t('auth.forgotPassword.didntReceive')}{' '}
                <button
                  onClick={() => setEmailSent(false)}
                  className="text-emerald-400 hover:text-emerald-300 font-medium"
                >
                  {t('auth.forgotPassword.tryAgain')}
                </button>
              </p>
            </div>
          </div>
        );
      }
      return (
        <form onSubmit={handleForgotPassword} className="space-y-6">
          <div>
            <label htmlFor="forgot-email" className="block text-sm font-medium text-gray-300 mb-2">
              {t('auth.login.emailLabel')}
            </label>
            <Input
              type="email"
              id="forgot-email"
              value={forgotEmail}
              onChange={(e) => setForgotEmail(e.target.value)}
              className="bg-white/5 border-white/20 text-white placeholder-gray-500"
              placeholder={t('auth.login.emailPlaceholder')}
              required
            />
          </div>
          <div className="flex space-x-3">
            <Button type="button" variant="outline" className="flex-1 border-white/20 text-white hover:bg-white/10" onClick={resetForgotPassword}>
              {t('auth.forgotPassword.cancelBtn')}
            </Button>
            <Button type="submit" className="flex-1 bg-emerald-600 hover:bg-emerald-500" disabled={loading}>
              {loading ? <Loader2 className="mr-2 h-5 w-5 animate-spin" /> : t('auth.forgotPassword.sendLinkBtn')}
            </Button>
          </div>
        </form>
      );
    }
    return (
      <form onSubmit={handleLogin} className="space-y-6">
        <div>
          <label htmlFor="email" className="block text-sm font-medium text-gray-300 mb-2">
            {t('auth.login.emailLabel')}
          </label>
          <Input
            type="email"
            id="email"
            name="email"
            value={formData.email}
            onChange={handleInputChange}
            className="bg-white/5 border-white/20 text-white placeholder-gray-500"
            placeholder={t('auth.login.emailPlaceholder')}
            required
          />
        </div>
        <div>
          <label htmlFor="password" className="block text-sm font-medium text-gray-300 mb-2">
            {t('auth.login.passwordLabel')}
          </label>
          <div className="relative">
            <Input
              type={showPassword ? "text" : "password"}
              id="password"
              name="password"
              value={formData.password}
              onChange={handleInputChange}
              className="pr-12 bg-white/5 border-white/20 text-white placeholder-gray-500"
              placeholder={t('auth.login.passwordPlaceholder')}
              required
            />
            <button
              type="button"
              className="absolute inset-y-0 right-0 pr-3 flex items-center z-10 text-gray-400 hover:text-white"
              onClick={() => setShowPassword(!showPassword)}
            >
              {showPassword ? <EyeOff className="h-5 w-5" /> : <Eye className="h-5 w-5" />}
            </button>
          </div>
        </div>
        <div className="flex items-center justify-between">
          <div className="flex items-center">
            <input id="remember-me" name="remember-me" type="checkbox" className="h-4 w-4 text-emerald-500 bg-gray-700 border-gray-600 rounded focus:ring-emerald-600" />
            <label htmlFor="remember-me" className="ml-2 block text-sm text-gray-300">
              {t('auth.login.rememberMe')}
            </label>
          </div>
          <button type="button" onClick={() => setShowForgotPassword(true)} className="text-sm text-emerald-400 hover:text-emerald-300 font-medium">
            {t('auth.login.forgotPassword')}
          </button>
        </div>
        <Button type="submit" className="w-full py-3 text-lg font-medium bg-emerald-600 hover:bg-emerald-500" disabled={loading}>
          {loading ? <Loader2 className="mr-2 h-5 w-5 animate-spin" /> : t('auth.login.loginBtn')}
        </Button>
      </form>
    );
  };

  return (
    <div className="min-h-screen flex items-center justify-center bg-gray-900 text-white p-4 relative overflow-hidden">
      <LanguageSwitcher className="absolute top-6 right-6 z-20" />
      {/* Top Header with Language Switcher */}
      <div className="absolute top-0 right-0 z-20 p-6">
        <LanguageSwitcher />
      </div>

      {/* Animated Background */}
      <div className="absolute inset-0 z-0 opacity-60" style={{ perspective: '1000px' }}>
        <div className="absolute inset-0 transition-transform duration-500 ease-out" style={{ transform: `translateX(${mousePosition.x * -15}px) translateY(${mousePosition.y * -15}px)` }}><div className="absolute top-0 -left-4 w-72 h-72 bg-purple-500/70 rounded-full filter blur-3xl animate-blob"></div></div>
        <div className="absolute inset-0 transition-transform duration-500 ease-out" style={{ transform: `translateX(${mousePosition.x * 20}px) translateY(${mousePosition.y * 20}px)` }}><div className="absolute top-0 -right-4 w-72 h-72 bg-emerald-500/70 rounded-full filter blur-3xl animate-blob animation-delay-2000"></div></div>
        <div className="absolute inset-0 transition-transform duration-500 ease-out" style={{ transform: `translateX(${mousePosition.x * -25}px) translateY(${mousePosition.y * -25}px)` }}><div className="absolute -bottom-8 left-20 w-72 h-72 bg-green-500/70 rounded-full filter blur-3xl animate-blob animation-delay-4000"></div></div>
        <div className="absolute inset-0 transition-transform duration-500 ease-out" style={{ transform: `translateX(${mousePosition.x * 10}px) translateY(${mousePosition.y * 10}px)` }}><div className="absolute -bottom-24 right-20 w-96 h-96 bg-teal-500/60 rounded-full filter blur-3xl animate-blob animation-delay-3000"></div></div>
        <div className="absolute inset-0 transition-transform duration-500 ease-out" style={{ transform: `translateX(${mousePosition.x * -5}px) translateY(${mousePosition.y * -5}px)` }}><div className="absolute top-1/2 left-1/2 -translate-x-1/2 -translate-y-1/2 w-96 h-96 bg-indigo-500/50 rounded-full filter blur-3xl animate-blob animation-delay-5000"></div></div>
      </div>
      <style>{`@keyframes blob { 0% { transform: translate(0px, 0px) scale(1); } 33% { transform: translate(30px, -50px) scale(1.1); } 66% { transform: translate(-20px, 20px) scale(0.9); } 100% { transform: translate(0px, 0px) scale(1); } } .animate-blob { animation: blob 7s infinite; } .animation-delay-2000 { animation-delay: 2s; } .animation-delay-3000 { animation-delay: 3s; } .animation-delay-4000 { animation-delay: 4s; } .animation-delay-5000 { animation-delay: 5s; }`}</style>

      <div className="w-full max-w-md z-10">
        <div className="text-center mb-8">
          <Link to="/" className="group inline-block">
            <div className="w-16 h-16 bg-emerald-600 rounded-2xl flex items-center justify-center shadow-lg shadow-emerald-600/30 group-hover:shadow-xl transition-all duration-300 transform group-hover:scale-105 mx-auto mb-4">
              <ShoppingCart className="w-8 h-8 text-white" />
            </div>
            <h1 className="text-2xl font-bold text-white group-hover:text-emerald-400 transition-colors">
              {showForgotPassword ? t('auth.forgotPassword.title') : t('auth.login.title')}
            </h1>
          </Link>
          <p className="text-gray-400 mt-2">
            {showForgotPassword 
              ? (emailSent ? t('auth.forgotPassword.sentSubtitle') : t('auth.forgotPassword.subtitle'))
              : t('auth.login.subtitle')
            }
          </p>
        </div>

        <div className="bg-black/20 backdrop-blur-lg border border-white/10 rounded-2xl p-8">
          {renderContent()}

          {!showForgotPassword && (
            <>
              <div className="relative my-6">
                <div className="absolute inset-0 flex items-center">
                  <span className="w-full border-t border-white/10" />
                </div>
                <div className="relative flex justify-center text-xs uppercase">
                  <span className="bg-gray-800/50 px-2 text-gray-400 backdrop-blur-sm">{t('auth.login.orContinueWith')}</span>
                </div>
              </div>
              <div className="grid grid-cols-2 gap-4">
                <div className="flex items-center justify-center">
                  <GoogleLoginButton
                    clientId={import.meta.env.VITE_GOOGLE_CLIENT_ID}
                    disabled={loading}
                    onCredential={handleGoogleCredential}
                    onError={handleGoogleError}
                    unavailableLabel={t('auth.login.googleUnavailable')}
                    loadingLabel={t('auth.login.googleLoading')}
                  />
                </div>
                <Button variant="outline" className="border-white/20 text-white hover:bg-white/10">
                  <svg className="mr-2 h-4 w-4" aria-hidden="true" focusable="false" data-prefix="fab" data-icon="facebook-f" role="img" xmlns="http://www.w3.org/2000/svg" viewBox="0 0 320 512"><path fill="currentColor" d="M279.1 288l14.22-92.66h-88.91v-60.13c0-25.35 12.42-50.06 52.24-50.06h40.42V6.26S260.4 0 225.4 0c-73.22 0-121.1 44.38-121.1 124.7v70.62H22.89V288h81.39v224h100.2V288z"></path></svg>
                  Facebook
                </Button>
              </div>
            </>
          )}
        </div>

        {!showForgotPassword && (
          <div className="mt-6 text-center">
            <p className="text-sm text-gray-400">
              {t('auth.login.noAccount')}{' '}
              <Link to="/auth/onboarding" className="font-medium text-emerald-400 hover:text-emerald-300 hover:underline">
                {t('auth.login.registerHere')}
              </Link>
            </p>
          </div>
        )}
      </div>
    </div>
  );
};

export default Login;
