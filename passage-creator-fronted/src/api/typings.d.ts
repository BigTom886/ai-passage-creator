declare namespace API {
  type ArticleFullVO = {
    mainTitle?: string;
    subTitle?: string;
    fullContent?: string;
  };

  type ArticleQueryRequest = {
    pageNum?: number;
    pageSize?: number;
    sortField?: string;
    sortOrder?: string;
    userId?: number;
    status?: string;
    searchKey?: string;
  };

  type ArticleVO = {
    id?: number;
    taskId?: string;
    userId?: number;
    topic?: string;
    style?: string;
    userDescription?: string;
    mainTitle?: string;
    subTitle?: string;
    titleOptions?: TitleOption[];
    outline?: OutlineItem[];
    content?: string;
    fullContent?: string;
    coverImage?: string;
    images?: ImageItem[];
    status?: string;
    phase?: string;
    errorMessage?: string;
    createTime?: string;
    completedTime?: string;
  };

  type BaseResponseArticleFullVO = {
    code?: number;
    data?: ArticleFullVO;
    message?: string;
  };

  type BaseResponseArticleVO = {
    code?: number;
    data?: ArticleVO;
    message?: string;
  };

  type BaseResponseBoolean = {
    code?: number;
    data?: boolean;
    message?: string;
  };

  type BaseResponseListMapStringString = {
    code?: number;
    data?: Record<string, any>[];
    message?: string;
  };

  type BaseResponseListPaymentRecord = {
    code?: number;
    data?: PaymentRecord[];
    message?: string;
  };

  type BaseResponseLoginUserVO = {
    code?: number;
    data?: LoginUserVO;
    message?: string;
  };

  type BaseResponseLong = {
    code?: number;
    data?: number;
    message?: string;
  };

  type BaseResponsePageArticleVO = {
    code?: number;
    data?: PageArticleVO;
    message?: string;
  };

  type BaseResponsePageUserVO = {
    code?: number;
    data?: PageUserVO;
    message?: string;
  };

  type BaseResponseString = {
    code?: number;
    data?: string;
    message?: string;
  };

  type BaseResponseTitleResult = {
    code?: number;
    data?: TitleResult;
    message?: string;
  };

  type confirmContentParams = {
    taskId: string;
  };

  type confirmOutlineParams = {
    taskId: string;
  };

  type confirmTitleParams = {
    taskId: string;
  };

  type ContentConfirmRequest = {
    content?: string;
  };

  type DeleteRequest = {
    id?: number;
  };

  type exportPdfParams = {
    taskId: string;
  };

  type generateParams = {
    topic: string;
    style?: string;
    imageSources?: string;
  };

  type getByTaskIdParams = {
    taskId: string;
  };

  type getFullArticleParams = {
    taskId: string;
  };

  type ImageItem = {
    position?: number;
    url?: string;
    method?: string;
    keywords?: string;
    sectionTitle?: string;
    description?: string;
  };

  type imageTestParams = {
    keywords: string;
  };

  type LoginUserVO = {
    id?: number;
    userAccount?: string;
    userName?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
    createTime?: string;
    updateTime?: string;
    vipTime?: string;
  };

  type OutlineConfirmRequest = {
    sections?: OutlineSection[];
  };

  type OutlineItem = {
    section?: number;
    title?: string;
    points?: string[];
  };

  type OutlineSection = {
    title?: string;
    points?: string[];
  };

  type PageArticleVO = {
    records?: ArticleVO[];
    pageNumber?: number;
    pageSize?: number;
    totalPage?: number;
    totalRow?: number;
    optimizeCountQuery?: boolean;
  };

  type PageUserVO = {
    records?: UserVO[];
    pageNumber?: number;
    pageSize?: number;
    totalPage?: number;
    totalRow?: number;
    optimizeCountQuery?: boolean;
  };

  type PaymentRecord = {
    id?: number;
    userId?: number;
    stripeSessionId?: string;
    stripePaymentIntentId?: string;
    amount?: number;
    currency?: string;
    status?: string;
    productType?: string;
    description?: string;
    refundTime?: string;
    refundReason?: string;
    createTime?: string;
    updateTime?: string;
  };

  type refundParams = {
    reason?: string;
  };

  type SseEmitter = {
    timeout?: number;
  };

  type streamParams = {
    taskId: string;
  };

  type TitleConfirmRequest = {
    mainTitle?: string;
    subTitle?: string;
  };

  type TitleOption = {
    mainTitle?: string;
    subTitle?: string;
  };

  type titleParams = {
    topic: string;
    style?: string;
  };

  type TitleResult = {
    mainTitle?: string;
    subTitle?: string;
  };

  type UserCreateRequest = {
    userName?: string;
    userAccount?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
  };

  type UserLoginRequest = {
    userAccount?: string;
    userPassword?: string;
  };

  type UserQueryRequest = {
    pageNum?: number;
    pageSize?: number;
    sortField?: string;
    sortOrder?: string;
    id?: number;
    userName?: string;
    userAccount?: string;
    userProfile?: string;
    userRole?: string;
  };

  type UserRegisterRequest = {
    userAccount?: string;
    userPassword?: string;
    checkPassword?: string;
  };

  type UserUpdateRequest = {
    id?: number;
    userName?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
  };

  type UserVO = {
    id?: number;
    userAccount?: string;
    userName?: string;
    userAvatar?: string;
    userProfile?: string;
    userRole?: string;
    createTime?: string;
  };
}
