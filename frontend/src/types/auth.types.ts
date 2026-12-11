export type LoginRequest = {
  email: string;
  password: string;
};

export interface AuthContextType {
  accessToken: string | null;
  status: AuthStatus;
  login: (request: LoginRequest) => void;
  logout: () => void;
  startDemo: () => void;
  canStartDemo: boolean;
  isStartingDemo: boolean;
  isLogin: boolean;
}

export type TokenResponse = {
  accessToken: string;
  expiration?: string;
};

export type AuthStatus = 'loading' | 'authed' | 'guest';
